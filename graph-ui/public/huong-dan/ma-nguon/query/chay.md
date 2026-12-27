# Cypher: chạy

Thuộc module [`query`](../query.md).

Trang này có 24 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Branch.java`](#branchjava) | Record | Một nhánh còn phải làm tiếp của `ParallelSegment`. |
| [`BranchRunner.java`](#branchrunnerjava) | Lớp | Làm các nhánh của một đoạn câu trên luồng đang chạy. |
| [`ClausePlanner.java`](#clauseplannerjava) | Lớp | Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần. |
| [`Interpreter.java`](#interpreterjava) | Lớp | Chạy một câu Cypher đã đọc thành cây. |
| [`NestedQuery.java`](#nestedqueryjava) | Lớp | `CALL { … }`: với mỗi dòng, chạy trọn câu bên trong rồi ghép từng kết quả của nó vào dòng đó. |
| [`NextClause.java`](#nextclausejava) | Interface | Dựng phần còn lại của câu, khi đã biết mệnh đề đang dựng để lại những biến nào. |
| [`OperationRecorder.java`](#operationrecorderjava) | Lớp | Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE. |
| [`ParallelSegment.java`](#parallelsegmentjava) | Lớp | Một đoạn của câu mà nhiều luồng cùng làm được: từ lệnh đầu tới WITH hoặc RETURN đầu tiên phải gom các dòng lại một chỗ. |
| [`Projection.java`](#projectionjava) | Record | Một mệnh đề WITH hoặc RETURN đã kiểm tra xong, sẵn sàng để chạy. |
| [`ProjectionBuilder.java`](#projectionbuilderjava) | Lớp | Dựng WITH và RETURN. |
| [`QueryContext.java`](#querycontextjava) | Record | Đồ nghề chung của một câu đang chạy. |
| [`QueryPipeline.java`](#querypipelinejava) | Lớp | Nối các mệnh đề của một câu thành chuỗi nơi nhận. |
| [`ReadClauseBuilder.java`](#readclausebuilderjava) | Lớp | Dựng những mệnh đề chỉ đọc: MATCH, UNWIND và các lệnh `CALL db.…` liệt kê tên. |
| [`WriteClauseBuilder.java`](#writeclausebuilderjava) | Lớp | Dựng những mệnh đề ghi: CREATE, MERGE, SET, DELETE. |
| [`WriteClauses.java`](#writeclausesjava) | Lớp | Các lệnh ghi: CREATE, SET, DELETE. |
| [`AggregateTotal.java`](#aggregatetotaljava) | Lớp | Kết quả đang cộng dồn của một hàm gộp trong một nhóm. |
| [`Aggregation.java`](#aggregationjava) | Lớp | WITH và RETURN có hàm gộp: các dòng giống nhau ở mọi cột không gộp thì vào chung một nhóm, mỗi nhóm cho ra một dòng. |
| [`AllRows.java`](#allrowsjava) | Lớp | Giữ lại cho tới khi đủ mọi dòng, làm một việc với tất cả, rồi mới đưa đi tiếp. |
| [`DistinctRows.java`](#distinctrowsjava) | Lớp | DISTINCT: dòng nào giống một dòng đã gặp ở mọi cột thì bỏ. |
| [`EachRow.java`](#eachrowjava) | Lớp | Xử lý từng dòng một, mỗi dòng cho ra không, một hoặc nhiều dòng. |
| [`ResultSender.java`](#resultsenderjava) | Lớp | Đưa các dòng của RETURN cho bên hỏi. |
| [`RowConsumer.java`](#rowconsumerjava) | Interface | Nơi nhận các dòng mà mệnh đề phía trước đưa ra. |
| [`SkipLimit.java`](#skiplimitjava) | Lớp | SKIP và LIMIT: bỏ những dòng đầu, rồi chỉ đưa đi tiếp đủ số dòng cần. |
| [`Sorting.java`](#sortingjava) | Lớp | ORDER BY. |

## `Branch.java`

*Record, 21 dòng, `query/cypher/run/Branch.java`.*

Một nhánh còn phải làm tiếp của `ParallelSegment`.

Hạt giống: từ đây mọc ra một nhánh việc. Chứa đủ mọi thứ để luồng khác làm tiếp.

- `clause`: đang ở mệnh đề thứ mấy của đoạn
- `place`: đang ở chỗ nào của lệnh MATCH đó

**Dùng của dự án:** [`MatchPlace`](tim-mau.md#matchplacejava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 12
record Branch(int clause, MatchPlace place) {
```

- **Dòng 12.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Branch.startOf`

Bắt đầu mệnh đề này với dòng này.

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren), [`ParallelSegment.row`](#parallelsegmentrow).*

```java 14
static Branch startOf(int clause, Row row) {
    return new Branch(clause, MatchPlace.start(row));
}
```

### `Branch.row`

*Ai gọi: [`BranchRunner.Siblings.placeInParent`](#branchrunnersiblingsplaceinparent), [`BranchRunner.children`](#branchrunnerchildren), [`BranchRunner.finish`](#branchrunnerfinish).*

```java 18
Row row() {
    return place.row();
}
```

## `BranchRunner.java`

*Lớp, 265 dòng, `query/cypher/run/BranchRunner.java`.*

Làm các nhánh của một đoạn câu trên luồng đang chạy. Luồng nào cũng đi sâu dần như khi chỉ có một luồng, nhưng giữ riêng một chồng những nhánh chưa đi. Lúc có luồng khác rảnh thì nó giao cả chồng đó ra, và chia nhỏ những nhánh ở đáy, vì đó thường là những nhánh nặng nhất.

Mọi luồng dùng chung một đối tượng này; đồ nghề riêng của từng luồng là `QueryPipeline` đưa vào mỗi lần gọi.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `ArrayList` (danh sách co giãn được), `Deque` (hàng đợi hai đầu), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `AtomicInteger` (số đếm nhiều luồng tăng an toàn).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`ParallelExecutor`](../execution/hop-dong.md#parallelexecutorjava), [`Evaluator`](gia-tri.md#evaluatorjava), [`MatchPlace`](tim-mau.md#matchplacejava), [`SearchSplitter`](tim-mau.md#searchsplitterjava), [`RowConsumer`](#rowconsumerjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`Clause`](cu-phap.md#clausejava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 29
final class BranchRunner {
    /** Đọc cả một loại thì chia nhiều nhất chừng này khúc. */
    private static final int MOST_PARTS = 128;
    /**
     * Giao nhiều nhất chừng này nhánh của một đỉnh; đỉnh còn nhiều cạnh hơn nữa thì cắt phần còn lại thành từng khúc.
     */
    static final int MOST_BRANCHES = 1024;
    /** Đã thử chia chừng này lần mà lần nào cũng quá ít dữ liệu thì thôi, vì mỗi lần thử phải hỏi kho. */
    private static final int MOST_FAILED_SPLITS = 4;

    private final List<Clause> clauses;
    /** Lệnh MATCH cuối cùng của đoạn. */
    private final int lastMatch;

    private final AtomicInteger failedSplits = new AtomicInteger();
```

- **Dòng 31.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 39.** `clauses`: danh sách có thứ tự. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 43.** `failedSplits`: số đếm nhiều luồng tăng an toàn.

### `BranchRunner (tạo)`

*Ai gọi: [`ParallelSegment`](#parallelsegment-tạo).*

```java 45
BranchRunner(List<Clause> clauses) {
    this.clauses = clauses;
    this.lastMatch = IntStream.range(0, clauses.size())
            .filter(at -> clauses.get(at) instanceof Clause.Match)
            .max()
            .orElseThrow();
}
```

- **Dòng 46.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 47.** `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 48.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `BranchRunner.Siblings`

Những nhánh cùng mọc ra từ một nhánh, đọc tới đâu đưa ra tới đó.

```java 54
private final class Siblings implements AutoCloseable {
    private final QueryPipeline tools;
    /** Null là những nhánh này được giao cho, không mọc ra từ đâu cả. */
    private final Branch parent;

    private final Stream<Branch> source;
    private final Iterator<Branch> branches;
```

- **Dòng 54.** `implements`: `AutoCloseable`.
- **Dòng 55.** `tools`: [`QueryPipeline`](#querypipelinejava). Nối các mệnh đề của một câu thành chuỗi nơi nhận.
- **Dòng 59.** `source`: xử lý từng phần tử: lọc, đổi, gom.
- **Dòng 60.** `branches`: lấy từng phần tử một, không cần có sẵn tất cả.

### `BranchRunner.Siblings (tạo)`

*Ai gọi: [`BranchRunner.run`](#branchrunnerrun), [`BranchRunner.goDeeper`](#branchrunnergodeeper).*

```java 62
Siblings(QueryPipeline tools, Branch parent, Stream<Branch> source) {
    this.tools = tools;
    this.parent = parent;
    this.source = source;
    this.branches = source.iterator();
}
```

### `BranchRunner.Siblings.takeRemaining`

Lấy hết những nhánh còn lại.

*Ai gọi: [`BranchRunner.divide`](#branchrunnerdivide).*

```java 70
List<Branch> takeRemaining() {
    MatchPlan plan = parent == null ? null : tools.plan(clauses.get(parent.clause()));
    boolean cuttable = plan != null && SearchSplitter.followsEdges(plan, parent.place());
    List<Branch> remaining = new ArrayList<>();
    while ((!cuttable || remaining.size() < MOST_BRANCHES) && branches.hasNext()) {
        remaining.add(branches.next());
    }
    if (cuttable && remaining.size() == MOST_BRANCHES) {
        Relationship latest =
                SearchSplitter.edgeBetween(plan, parent.place(), placeInParent(remaining.getLast()));
        remaining.addAll(
                branchesAt(parent, splitter(tools).splitRemaining(plan, parent.place(), latest, MOST_PARTS)));
    }
    return remaining;
}
```

- **Dòng 71.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 72.** [`SearchSplitter.followsEdges`](tim-mau.md#searchsplitterfollowsedges): Chỗ này đi theo các cạnh của một đỉnh, nên đang đi dở thì cắt phần còn lại bằng `splitRemaining` được.
- **Dòng 79.** [`SearchSplitter.edgeBetween`](tim-mau.md#searchsplitteredgebetween): Cạnh vừa đi từ `place` để tới `child`. [`BranchRunner.Siblings.placeInParent`](#branchrunnersiblingsplaceinparent): Nhánh con đã sang mệnh đề sau thì đổi về chỗ tương ứng trong lệnh MATCH của nhánh cha. `getLast` của `List`: phần tử cuối.
- **Dòng 81.** [`SearchSplitter.splitRemaining`](tim-mau.md#searchsplittersplitremaining): Những gì còn lại sau khi đã đi từ `place` theo `latest`, chia thành nhiều khúc.

### `BranchRunner.Siblings.placeInParent`

Nhánh con đã sang mệnh đề sau thì đổi về chỗ tương ứng trong lệnh MATCH của nhánh cha.

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](#branchrunnersiblingstakeremaining).*

```java 87
private MatchPlace placeInParent(Branch child) {
    return child.clause() == parent.clause()
            ? child.place()
            : parent.place().passed(child.row());
}
```

- **Dòng 90.** [`MatchPlace.passed`](tim-mau.md#matchplacepassed): Làm xong bước này và được dòng `found`.

### `BranchRunner.Siblings.close`

*Ai gọi: [`BranchRunner.run`](#branchrunnerrun).*

```java 93
@Override
public void close() {
    source.close();
}
```

- **Dòng 93.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `BranchRunner.run`

Làm những nhánh này tới hết đoạn. Có luồng khác rảnh thì dừng lại và để phần còn lại trên bàn.

Vòng lặp chính của mọi luồng, kể cả luồng chính.

- Trả về: false là không cần thêm dòng nào nữa

*Ai gọi: [`ParallelSegment.work`](#parallelsegmentwork), [`ParallelSegment.Helper.work`](#parallelsegmenthelperwork).*

```java 104
boolean run(QueryPipeline tools, List<Branch> given, ParallelExecutor.Desk<List<Branch>> desk) {
    Deque<Siblings> stack = new ArrayDeque<>();
    stack.push(new Siblings(tools, null, given.stream()));
    try {
        // Luôn làm ít nhất một bước rồi mới nhả việc, để lần giao nào cũng đi được thêm.
        for (boolean begun = false; !stack.isEmpty(); begun = true) {
            if (begun && desk.hungry()) {
                desk.leave(divide(stack, desk.parts()));
                return true;
            }
            if (!stack.peek().branches.hasNext()) {
                stack.pop().close();
            } else if (!goDeeper(tools, stack.peek().branches.next(), stack)) {
                return false;
            }
        }
        return true;
    } finally {
        stack.forEach(Siblings::close);
    }
}
```

- **Dòng 106.** `push` của `Deque`: đặt lên đầu. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 110.** `if (begun && desk.hungry()) {`: Có luồng đang đói việc thì dừng, chia phần còn lại rồi đưa lên bàn.
- **Dòng 111.** [`ParallelExecutor.Desk.leave`](../execution/hop-dong.md#parallelexecutordesk): Để lại những phần chưa làm; chúng được nối ngay sau phần đang làm. [`BranchRunner.divide`](#branchrunnerdivide): Chia những nhánh còn lại thành các phần việc, theo đúng thứ tự. [`ParallelExecutor.Desk.parts`](../execution/hop-dong.md#parallelexecutordesk): Nên chia những gì để lại thành chừng này phần.
- **Dòng 114.** `peek` của `Deque`: nhìn đầu hàng mà không lấy ra.
- **Dòng 115.** `pop` của `Deque`: lấy ra từ đầu.
- **Dòng 116.** [`BranchRunner.goDeeper`](#branchrunnergodeeper): Đi tiếp nhánh này: làm nốt nếu chỉ còn ít việc, không thì xếp các nhánh con lên đầu chồng.
- **Dòng 121.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 122.** `forEach` của `Iterable`: làm một việc với từng phần tử. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `BranchRunner.goDeeper`

Đi tiếp nhánh này: làm nốt nếu chỉ còn ít việc, không thì xếp các nhánh con lên đầu chồng.

*Ai gọi: [`BranchRunner.run`](#branchrunnerrun).*

```java 127
private boolean goDeeper(QueryPipeline tools, Branch branch, Deque<Siblings> stack) {
    if (isOnLastEdge(tools, branch)) {
        List<MatchPlace> remaining = followLastEdges(tools, branch);
        if (remaining != null && !remaining.isEmpty()) {
            stack.push(new Siblings(tools, null, branchesAt(branch, remaining).stream()));
        }
        return remaining != null;
    }
    if (isDivisible(tools, branch)) {
        stack.push(new Siblings(tools, branch, children(tools, branch)));
        return true;
    }
    return finish(tools, branch);
}
```

- **Dòng 128.** [`BranchRunner.isOnLastEdge`](#branchrunnerisonlastedge): Nhánh này chỉ còn đi qua một cạnh nữa là không phải đọc gì thêm.
- **Dòng 129.** [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges): Đi nốt cạnh đó.
- **Dòng 135.** [`BranchRunner.isDivisible`](#branchrunnerisdivisible): Từ đây còn phải đọc thêm nhiều, và biết cách làm từng bước một.
- **Dòng 136.** [`BranchRunner.children`](#branchrunnerchildren): Làm một bước của nhánh này, đưa ra các nhánh con.
- **Dòng 139.** [`BranchRunner.finish`](#branchrunnerfinish): Làm nhánh này một mạch tới hết đoạn.

### `BranchRunner.divide`

Chia những nhánh còn lại thành các phần việc, theo đúng thứ tự. Chỉ chia nhỏ những nhánh gần đáy, còn trên ngọn thì gom lại một phần.

*Ai gọi: [`BranchRunner.run`](#branchrunnerrun).*

```java 146
private List<List<Branch>> divide(Deque<Siblings> stack, int parts) {
    List<List<Branch>> pieces = new ArrayList<>();
    List<Branch> top = new ArrayList<>();
    for (Iterator<Siblings> each = stack.descendingIterator(); each.hasNext(); ) {
        Siblings siblings = each.next();
        List<Branch> remaining = siblings.takeRemaining();
        if (pieces.size() < parts && remaining.stream().anyMatch(branch -> isHeavy(siblings.tools, branch))) {
            pieces.addAll(0, cut(remaining, Math.ceilDiv(remaining.size(), parts)));
        } else {
            top.addAll(0, remaining);
        }
    }
    if (!top.isEmpty()) {
        pieces.addFirst(top);
    }
    return pieces;
}
```

- **Dòng 151.** [`BranchRunner.Siblings.takeRemaining`](#branchrunnersiblingstakeremaining): Lấy hết những nhánh còn lại.
- **Dòng 152.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 153.** Nhánh trên ngọn phải ra trước, nên phần của đáy xếp sau. Giữ đúng thứ tự khi ghép. `ceilDiv` của `Math`: chia rồi làm tròn lên.

### `BranchRunner.cut`

*Ai gọi: [`BranchRunner.divide`](#branchrunnerdivide).*

```java 164
private static List<List<Branch>> cut(List<Branch> branches, int size) {
    List<List<Branch>> pieces = new ArrayList<>();
    for (int from = 0; from < branches.size(); from += size) {
        pieces.add(branches.subList(from, Math.min(branches.size(), from + size)));
    }
    return pieces;
}
```

- **Dòng 167.** `subList` của `List`: một khúc của danh sách, chưa chép ra. `min` của `Math`: lấy số nhỏ hơn.

### `BranchRunner.isHeavy`

*Ai gọi: [`BranchRunner.divide`](#branchrunnerdivide).*

```java 172
private boolean isHeavy(QueryPipeline tools, Branch branch) {
    return branch.place().part() != null || isDivisible(tools, branch);
}
```

### `BranchRunner.isDivisible`

Từ đây còn phải đọc thêm nhiều, và biết cách làm từng bước một.

*Ai gọi: [`BranchRunner.goDeeper`](#branchrunnergodeeper), [`BranchRunner.isHeavy`](#branchrunnerisheavy).*

```java 177
private boolean isDivisible(QueryPipeline tools, Branch branch) {
    return switch (clauses.get(branch.clause())) {
        case Clause.Match match
        when !match.optional() ->
            SearchSplitter.needsMoreReads(tools.plan(match), branch.place()) || branch.clause() < lastMatch;
        case Clause.Project _, Clause.Unwind _ -> branch.clause() < lastMatch;
        default -> false;
    };
}
```

- **Dòng 178.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 181.** [`SearchSplitter.needsMoreReads`](tim-mau.md#searchsplitterneedsmorereads): Từ chỗ này còn phải đọc nhiều thứ nối tiếp nhau.

### `BranchRunner.children`

Làm một bước của nhánh này, đưa ra các nhánh con.

*Ai gọi: [`BranchRunner.goDeeper`](#branchrunnergodeeper).*

```java 188
private Stream<Branch> children(QueryPipeline tools, Branch branch) {
    int next = branch.clause() + 1;
    return switch (clauses.get(branch.clause())) {
        case Clause.Unwind unwind -> itemsOf(tools, unwind, branch.row()).map(row -> Branch.startOf(next, row));
        case Clause.Project project -> {
            Evaluator evaluator = tools.context().evaluator();
            Projection projection = tools.projection(project);
            Row shaped = projection.shape(evaluator, branch.row());
            yield evaluator.test(projection.where(), shaped)
                    ? Stream.of(Branch.startOf(next, shaped))
                    : Stream.empty();
        }
        case Clause match -> {
            MatchPlan plan = tools.plan(match);
            yield nextPlaces(tools, plan, branch.place())
                    .map(place -> place.at() == plan.steps().size()
                            ? Branch.startOf(next, place.row())
                            : new Branch(branch.clause(), place));
        }
    };
}
```

- **Dòng 191.** `map` của `Stream`: đổi từng phần tử thành thứ khác. [`Branch.startOf`](#branchstartof): Bắt đầu mệnh đề này với dòng này.
- **Dòng 192.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 195.** [`Projection.shape`](#projectionshape): Tính các cột từ một dòng, khi không có hàm gộp.
- **Dòng 196.** [`Evaluator.test`](gia-tri.md#evaluatortest): Điều kiện có đúng không. `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 197.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 202.** [`BranchRunner.nextPlaces`](#branchrunnernextplaces): Phải đọc cả một loại thì chia việc đọc thành nhiều khúc, không thì đi một bước.

### `BranchRunner.itemsOf`

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren).*

```java 210
private static Stream<Row> itemsOf(QueryPipeline tools, Clause.Unwind unwind, Row row) {
    QueryContext context = tools.context();
    return CypherValues.list(context.evaluator().value(unwind.list(), row)).stream()
            .map(item -> {
                context.data().budget().step();
                return row.with(unwind.variable(), item);
            });
}
```

- **Dòng 212.** [`CypherValues.list`](gia-tri.md#cyphervalueslist): Giá trị này phải là danh sách.
- **Dòng 214.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.

### `BranchRunner.nextPlaces`

Phải đọc cả một loại thì chia việc đọc thành nhiều khúc, không thì đi một bước.

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren).*

```java 220
private Stream<MatchPlace> nextPlaces(QueryPipeline tools, MatchPlan plan, MatchPlace place) {
    if (failedSplits.get() < MOST_FAILED_SPLITS) {
        List<MatchPlace> parts = splitter(tools).splitReading(plan, place, MOST_PARTS);
        if (parts.size() > 1) {
            return parts.stream();
        }
        if (parts.size() == 1) {
            failedSplits.incrementAndGet();
        }
    }
    return splitter(tools).nextPlaces(plan, place);
}
```

- **Dòng 222.** [`SearchSplitter.splitReading`](tim-mau.md#searchsplittersplitreading): Bước này phải đọc cả một loại hoặc một đoạn chỉ mục dài thì chia việc đọc thành nhiều khúc.
- **Dòng 226.** `if (parts.size() == 1) {`: Dữ liệu ít tới mức kho không chia được.
- **Dòng 227.** `incrementAndGet` của `AtomicInteger`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.
- **Dòng 230.** [`SearchSplitter.nextPlaces`](tim-mau.md#searchsplitternextplaces): Làm đúng một bước, hoặc một chặng của bước đi nhiều chặng, vừa đọc vừa đưa ra những chỗ phải làm tiếp.

### `BranchRunner.isOnLastEdge`

Nhánh này chỉ còn đi qua một cạnh nữa là không phải đọc gì thêm.

*Ai gọi: [`BranchRunner.goDeeper`](#branchrunnergodeeper).*

```java 234
private boolean isOnLastEdge(QueryPipeline tools, Branch branch) {
    return branch.clause() == lastMatch
            && clauses.get(lastMatch) instanceof Clause.Match match
            && !match.optional()
            && SearchSplitter.isOnLastEdge(tools.plan(match), branch.place());
}
```

- **Dòng 238.** [`SearchSplitter.isOnLastEdge`](tim-mau.md#searchsplitterisonlastedge): Từ đây chỉ còn đi qua đúng một cạnh nữa.

### `BranchRunner.followLastEdges`

Đi nốt cạnh đó. Trả về phần chưa đi nếu đỉnh có quá nhiều cạnh, hoặc null là không cần thêm dòng nào nữa.

*Ai gọi: [`BranchRunner.goDeeper`](#branchrunnergodeeper).*

```java 242
private List<MatchPlace> followLastEdges(QueryPipeline tools, Branch branch) {
    MatchPlan plan = tools.plan(clauses.get(lastMatch));
    RowConsumer next = tools.entry(clauses.get(lastMatch + 1));
    return splitter(tools).followLastEdges(plan, branch.place(), MOST_BRANCHES, MOST_PARTS, next::row);
}
```

- **Dòng 244.** [`QueryPipeline.entry`](#querypipelineentry): Chỗ nhận những dòng đi vào mệnh đề này.
- **Dòng 245.** [`SearchSplitter.followLastEdges`](tim-mau.md#searchsplitterfollowlastedges): Đi nốt cạnh cuối cùng từ đây một mạch. [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.

### `BranchRunner.finish`

Làm nhánh này một mạch tới hết đoạn. Trả về false là không cần thêm dòng nào nữa.

*Ai gọi: [`BranchRunner.goDeeper`](#branchrunnergodeeper), [`ParallelSegment.share`](#parallelsegmentshare).*

```java 249
boolean finish(QueryPipeline tools, Branch branch) {
    Clause clause = clauses.get(branch.clause());
    if (branch.place().fresh()) {
        return tools.entry(clause).row(branch.row());
    }
    RowConsumer next = tools.entry(clauses.get(branch.clause() + 1));
    return splitter(tools).resume(tools.plan(clause), branch.place(), next::row);
}
```

- **Dòng 251.** [`MatchPlace.fresh`](tim-mau.md#matchplacefresh): Chưa bắt đầu tìm.
- **Dòng 255.** [`SearchSplitter.resume`](tim-mau.md#searchsplitterresume): Làm tiếp từ đây cho tới hết mẫu.

### `BranchRunner.splitter`

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](#branchrunnersiblingstakeremaining), [`BranchRunner.nextPlaces`](#branchrunnernextplaces), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges), [`BranchRunner.finish`](#branchrunnerfinish).*

```java 258
private static SearchSplitter splitter(QueryPipeline tools) {
    return tools.context().matcher().splitter();
}
```

### `BranchRunner.branchesAt`

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](#branchrunnersiblingstakeremaining), [`BranchRunner.goDeeper`](#branchrunnergodeeper).*

```java 262
private static List<Branch> branchesAt(Branch parent, List<MatchPlace> places) {
    return places.stream().map(place -> new Branch(parent.clause(), place)).toList();
}
```

- **Dòng 263.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

## `ClausePlanner.java`

*Lớp, 43 dòng, `query/cypher/run/ClausePlanner.java`.*

Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`VariableKind`](cu-phap.md#variablekindjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`Planner`](ke-hoach.md#plannerjava), [`Clause`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava).

### Khai báo

```java 13
final class ClausePlanner {
    private final QueryContext context;
    private final OperationRecorder operations;

    ClausePlanner(QueryContext context, OperationRecorder operations) {
        this.context = context;
        this.operations = operations;
    }
```

- **Dòng 14.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 15.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.

### `ClausePlanner.plan`

- `where`: null là không có điều kiện

*Ai gọi: [`ReadClauseBuilder.buildMatch`](#readclausebuilderbuildmatch), [`WriteClauseBuilder.buildMerge`](#writeclausebuilderbuildmerge).*

```java 23
MatchPlan plan(Clause clause, List<Pattern> patterns, Expr where, Map<String, VariableKind> scope) {
    // Luồng giúp việc theo đúng kế hoạch của luồng chính.
    MatchPlan known = context.plans().get(clause);
    if (known != null) {
        return known;
    }
    MatchPlan plan = choose(patterns, where, scope);
    context.plans().put(clause, plan);
    return plan;
}
```

### `ClausePlanner.choose`

*Ai gọi: [`ClausePlanner.plan`](#clauseplannerplan).*

```java 34
private MatchPlan choose(List<Pattern> patterns, Expr where, Map<String, VariableKind> scope) {
    Planner planner = context.matcher().planner();
    if (!operations.isOn()) {
        return planner.plan(patterns, where, scope::containsKey);
    }
    MatchPlan plan = planner.explain(patterns, where, scope::containsKey, operations.expected());
    operations.addAll(plan.operations());
    return plan;
}
```

- **Dòng 39.** [`Planner.explain`](ke-hoach.md#plannerexplain): Như `plan`, nhưng kèm mô tả từng bước, và ghi thêm vào `advice()`. [`OperationRecorder.expected`](#operationrecorderexpected): Tới đây có khoảng bao nhiêu dòng.

## `Interpreter.java`

*Lớp, 148 dòng, `query/cypher/run/Interpreter.java`.*

Chạy một câu Cypher đã đọc thành cây.

Đường đi khi đọc code: `run` nhờ `QueryPipeline` nối các mệnh đề thành một chuỗi, rồi đẩy vào đầu chuỗi đúng một dòng trống. Dòng đó đi qua từng mệnh đề, mỗi mệnh đề thêm biến hoặc sinh thêm dòng, và RETURN đưa kết quả cho `Output`.

File dài nhất của dự án. Làm hai việc nối nhau:

1. **Dựng ống** (các hàm `compile`, `match`, `project`…): đi từ mệnh đề đầu tới mệnh đề cuối, mỗi mệnh đề tạo một `Rows` trỏ vào mệnh đề sau. Chưa đọc dữ liệu.
2. **Chạy** ([`Interpreter.run`](#interpreterrun)): đẩy một dòng rỗng vào đầu ống, rồi báo hết.

Đọc theo thứ tự: `run` → `compile` → `match` → `project` → các lớp nhỏ ở cuối file.

Khi sửa: phần dựng chạy **một lần** mỗi câu, phần trong lambda `(row, out) -> …` chạy **mỗi dòng**. Đặt nhầm việc nặng vào chỗ thứ hai là chậm đi hàng nghìn lần.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`QueryEngine.Output`](hop-dong.md#queryenginejava), [`EachRow`](#eachrowjava), [`RowConsumer`](#rowconsumerjava), [`CountPlan`](ke-hoach.md#countplanjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`ProfileMeter`](ke-hoach.md#profilemeterjava), [`Clause`](cu-phap.md#clausejava), [`Clause.Mode`](cu-phap.md#clausejava), [`Row`](gia-tri.md#rowjava), [`QueryPlan`](hop-dong.md#queryplanjava).

### Khai báo

```java 28
public final class Interpreter {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final Clause.Statement statement;
    private final Output output;
    private final QueryPipeline pipeline;
    /** Tên các cột trả về, chỉ biết sau khi dựng xong. */
    private final List<String> columns = new ArrayList<>();
```

- **Dòng 29.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 30.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.
- **Dòng 32.** `output`: [`QueryEngine.Output`](hop-dong.md#queryenginejava). Nơi nhận kết quả, từng dòng một, để câu trả về nhiều dòng không phải nằm hết trong bộ nhớ.
- **Dòng 33.** `pipeline`: [`QueryPipeline`](#querypipelinejava). Nối các mệnh đề của một câu thành chuỗi nơi nhận.

### `Interpreter (tạo)`

*Ai gọi: [`Interpreter.run`](#interpreterrun).*

```java 37
private Interpreter(LimitedGraphSession data, Clause.Statement statement, Output output) {
    ProfileMeter profileMeter = statement.mode() == Mode.PROFILE ? new ProfileMeter(data.budget()) : null;
    this.context = QueryContext.of(data, statement.writes(), profileMeter);
    this.operations =
            statement.mode() == Mode.RUN ? OperationRecorder.off() : OperationRecorder.recording(profileMeter);
    this.statement = statement;
    this.output = output;
    this.pipeline = QueryPipeline.of(context, operations, statement, this::sendRow);
}
```

- **Dòng 44.** [`QueryPipeline.of`](#querypipelineof): Cho cả câu.

### `Interpreter.run`

*Ai gọi: [`CypherEngine.run`](cu-phap.md#cypherenginerun).*

```java 47
public static void run(LimitedGraphSession data, Clause.Statement statement, Output output) {
    new Interpreter(data, statement, output).run();
}
```

### `Interpreter.verify`

Kiểm tra cả câu mà không chạy mệnh đề nào.

Dựng ống là đã kiểm tra trọn câu, nên muốn kiểm mà không chạy thì chỉ cần dựng.

*Ai gọi: [`CypherEngine.verify`](cu-phap.md#cypherengineverify).*

```java 52
public static void verify(LimitedGraphSession data, Clause.Statement statement) {
    QueryContext context = QueryContext.of(data, statement.writes(), null);
    build(QueryPipeline.of(context, OperationRecorder.off(), statement, row -> false), statement);
}
```

### `Interpreter.build`

*Ai gọi: [`Interpreter.verify`](#interpreterverify), [`Interpreter.buildParts`](#interpreterbuildparts).*

```java 57
private static List<RowConsumer> build(QueryPipeline pipeline, Clause.Statement statement) {
    return pipeline.build(statement, Collections.nCopies(statement.parts().size(), Map.of()));
}
```

- **Dòng 58.** [`QueryPipeline.build`](#querypipelinebuild): Dựng từng phần của câu, các phần được nối bằng UNION. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `Interpreter.run (2)`

*Ai gọi: [`Interpreter.run`](#interpreterrun).*

```java 61
private void run() {
    if (statement.writes() && statement.mode() != Mode.EXPLAIN) {
        context.data().editor();
    }
    List<RowConsumer> parts = buildParts();
    if (statement.mode() == Mode.EXPLAIN) {
        explain();
        return;
    }
    boolean returnsNothing = pipeline.returned().isEmpty();
    columns.addAll(
            returnsNothing
                    ? WriteClauses.COUNTS
                    : pipeline.returned().getFirst().keySet());
    output.columns(columns);
    execute(parts);
    if (returnsNothing) {
        output.row(context.writeClauses().counts());
    }
    if (statement.mode() == Mode.PROFILE) {
        output.plan(plan(true));
    }
}
```

- **Dòng 63.** [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor): Để ghi.
- **Dòng 67.** [`Interpreter.explain`](#interpreterexplain): Đưa ra kế hoạch, và cả dưới dạng bảng để chỗ nào chỉ hiện được bảng cũng xem được.
- **Dòng 74.** `getFirst` của `List`: phần tử đầu.
- **Dòng 75.** [`QueryEngine.Output.columns`](hop-dong.md#queryengineoutput): Đặt tên cột, gọi trước dòng đầu tiên.
- **Dòng 78.** [`QueryEngine.Output.row`](hop-dong.md#queryengineoutput): Trả về false khi đã đủ kết quả; từ đó các dòng gửi thêm đều bị bỏ qua.
- **Dòng 81.** [`QueryEngine.Output.plan`](hop-dong.md#queryengineoutputplan): Câu được chạy thế nào, khi người viết hỏi bằng EXPLAIN hoặc PROFILE.

### `Interpreter.buildParts`

*Ai gọi: [`Interpreter.run`](#interpreterrun-2).*

```java 85
private List<RowConsumer> buildParts() {
    List<RowConsumer> parts = build(pipeline, statement);
    return CountPlan.of(context.data().schema(), statement)
            .map(plan -> List.of(count(plan)))
            .orElse(parts);
}
```

- **Dòng 87.** [`CountPlan.of`](ke-hoach.md#countplanof): Rỗng nếu câu hỏi nhiều hơn một phép đếm.
- **Dòng 88.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có. `of` của `List`: danh sách ghi sẵn, không sửa được. [`Interpreter.count`](#interpretercount): Thay cả câu bằng một phép đếm khóa.
- **Dòng 89.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `Interpreter.execute`

*Ai gọi: [`Interpreter.run`](#interpreterrun-2).*

```java 92
private void execute(List<RowConsumer> parts) {
    try {
        for (RowConsumer part : parts) {
            part.row(Row.EMPTY);
            part.end();
        }
    } finally {
        pipeline.dismiss();
    }
}
```

- **Dòng 94.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 95.** `part.row(Row.EMPTY);`: Toàn bộ câu chạy trong dòng này. Một dòng rỗng đi vào, `MATCH` đầu tiên biến nó thành hàng loạt dòng.
- **Dòng 96.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `Interpreter.sendRow`

*Ai gọi: [`Interpreter`](#interpreter-tạo), [`Interpreter.count`](#interpretercount).*

```java 103
private boolean sendRow(Row row) {
    return output.row(columns.stream()
            .map(name -> context.evaluator().plain(row.get(name)))
            .toList());
}
```

- **Dòng 104.** `return output.row(columns.stream()`: Đích cuối của ống: đổi [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava) thành đỉnh, cạnh thật rồi đưa ra ngoài.
- **Dòng 105.** [`Evaluator.plain`](gia-tri.md#evaluatorplain): Đổi giá trị sang kiểu mà kết quả của câu được phép có.

### `Interpreter.count`

Thay cả câu bằng một phép đếm khóa.

*Ai gọi: [`Interpreter.buildParts`](#interpreterbuildparts).*

```java 110
private RowConsumer count(CountPlan plan) {
    operations.clear();
    PlanOperation operation = operations.add(
            plan.edges() ? Kind.COUNT_EDGES : Kind.COUNT_NODES, String.join(", ", plan.labels()), 1.0);
    return operations.connect(
            operation,
            this::sendRow,
            to -> new EachRow(
                    context.memory(), (row, out) -> out.row(row.with(plan.column(), countNow(plan))), to));
}
```

- **Dòng 113.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 114.** [`OperationRecorder.connect`](#operationrecorderconnect): Nối một bước vào trước `next`.

### `Interpreter.countNow`

*Ai gọi: [`Interpreter.count`](#interpretercount).*

```java 121
private long countNow(CountPlan plan) {
    LimitedGraphSession data = context.data();
    return plan.edges() ? data.countEdges(plan.labels()) : data.countVertices(plan.labels());
}
```

- **Dòng 123.** [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges): Như `countVertices`, với cạnh. [`LimitedGraphSession.countVertices`](../execution/hop-dong.md#limitedgraphsessioncountvertices): Số đỉnh của các loại này, rỗng là mọi loại.

### `Interpreter.plan`

*Ai gọi: [`Interpreter.run`](#interpreterrun-2), [`Interpreter.explain`](#interpreterexplain).*

```java 128
private QueryPlan plan(boolean measured) {
    return operations.show(measured, context.matcher().planner().advice());
}
```

- **Dòng 129.** [`Planner.advice`](ke-hoach.md#planneradvice): Lời khuyên gom được từ những lần chọn có giải thích.

### `Interpreter.explain`

Đưa ra kế hoạch, và cả dưới dạng bảng để chỗ nào chỉ hiện được bảng cũng xem được.

*Ai gọi: [`Interpreter.run`](#interpreterrun-2).*

```java 133
private void explain() {
    QueryPlan plan = plan(false);
    output.plan(plan);
    output.columns(List.of("Bước", "Việc", "Chi tiết", "Ước lượng số dòng"));
    sendSteps(plan.steps(), "");
}
```

### `Interpreter.sendSteps`

*Ai gọi: [`Interpreter.explain`](#interpreterexplain).*

```java 140
private void sendSteps(List<QueryPlan.Step> steps, String before) {
    for (int i = 0; i < steps.size(); i++) {
        QueryPlan.Step step = steps.get(i);
        String number = before + (i + 1);
        output.row(Arrays.asList(number, step.operator() + ": " + step.name(), step.detail(), step.expectedRows()));
        sendSteps(step.inner(), number + ".");
    }
}
```

## `NestedQuery.java`

*Lớp, 126 dòng, `query/cypher/run/NestedQuery.java`.*

`CALL { … }`: với mỗi dòng, chạy trọn câu bên trong rồi ghép từng kết quả của nó vào dòng đó. Câu bên trong không RETURN gì thì dòng đi tiếp như cũ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`VariableKind`](cu-phap.md#variablekindjava), [`RowConsumer`](#rowconsumerjava), [`Clause`](cu-phap.md#clausejava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 20
final class NestedQuery implements RowConsumer {
    private final QueryPipeline inner;
    private final List<RowConsumer> parts;
    /** Mỗi phần của câu bên trong thấy những biến nào của câu bên ngoài. */
    private final List<List<String>> visible;

    private final Set<String> added = new LinkedHashSet<>();
    private final Map<String, VariableKind> after;

    private RowConsumer next;
    private Row outer;
    private boolean wanted;
```

- **Dòng 20.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 21.** `inner`: [`QueryPipeline`](#querypipelinejava). Nối các mệnh đề của một câu thành chuỗi nơi nhận.
- **Dòng 22.** `parts`: danh sách có thứ tự.
- **Dòng 26.** `added`: tập hợp không trùng.
- **Dòng 27.** `after`: bảng tra từ khóa ra giá trị.
- **Dòng 29.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.
- **Dòng 30.** `outer`: [`Row`](gia-tri.md#rowjava). Một dòng đang đi qua các mệnh đề: tên biến và giá trị.

### `NestedQuery (tạo)`

- `operations`: nơi ghi các bước của câu bên trong

*Ai gọi: [`QueryPipeline.buildNested`](#querypipelinebuildnested).*

```java 34
NestedQuery(
        Clause.Nested call, Map<String, VariableKind> scope, QueryContext context, OperationRecorder operations) {
    List<Map<String, VariableKind>> scopes = call.statement().parts().stream()
            .map(part -> scopeOf(call, part, scope))
            .toList();
    this.visible = scopes.stream().map(seen -> List.copyOf(seen.keySet())).toList();
    this.inner = QueryPipeline.nested(context, operations, call.statement(), this::found);
    this.parts = inner.build(call.statement(), scopes);
    this.after = new LinkedHashMap<>(scope);
    for (Map<String, VariableKind> columns : inner.returned()) {
        columns.forEach((name, kind) -> addColumn(name, kind, scope));
    }
}
```

- **Dòng 37.** [`NestedQuery.scopeOf`](#nestedqueryscopeof): Những biến mà phần này của câu bên trong nhìn thấy.
- **Dòng 39.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 40.** [`QueryPipeline.nested`](#querypipelinenested): Cho câu nằm trong `CALL { … }`: dùng chung mọi thứ với câu bên ngoài, chỉ khác nơi nhận kết quả. [`NestedQuery.found`](#nestedqueryfound): Câu bên trong vừa đưa ra một dòng.
- **Dòng 41.** [`QueryPipeline.build`](#querypipelinebuild): Dựng từng phần của câu, các phần được nối bằng UNION.
- **Dòng 44.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `NestedQuery.scopeOf`

Những biến mà phần này của câu bên trong nhìn thấy.

*Ai gọi: [`NestedQuery`](#nestedquery-tạo).*

```java 49
private static Map<String, VariableKind> scopeOf(
        Clause.Nested call, List<Clause> part, Map<String, VariableKind> scope) {
    Map<String, VariableKind> seen = new LinkedHashMap<>(scope);
    List<String> imports = importsOf(call, part);
    for (String name : imports) {
        check(name.equals("*") || scope.containsKey(name), "Chưa có biến '%s'", name);
    }
    if (!imports.contains("*")) {
        seen.keySet().retainAll(imports);
    }
    return seen;
}
```

- **Dòng 52.** [`NestedQuery.importsOf`](#nestedqueryimportsof): Kiểu viết cũ: câu bên trong chỉ thấy những biến mà lệnh WITH đứng đầu nó nhắc tới.
- **Dòng 54.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `NestedQuery.importsOf`

Kiểu viết cũ: câu bên trong chỉ thấy những biến mà lệnh WITH đứng đầu nó nhắc tới.

*Ai gọi: [`NestedQuery.scopeOf`](#nestedqueryscopeof).*

```java 63
private static List<String> importsOf(Clause.Nested call, List<Clause> part) {
    if (call.imports() != null) {
        return call.imports();
    }
    if (!(part.getFirst() instanceof Clause.Project first) || first.returning()) {
        return List.of();
    }
    if (first.everything()) {
        return List.of("*");
    }
    return first.columns().stream()
            .flatMap(column -> ExprVariables.of(column.value()).stream())
            .toList();
}
```

- **Dòng 74.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.

### `NestedQuery.addColumn`

*Ai gọi: [`NestedQuery`](#nestedquery-tạo).*

```java 78
private void addColumn(String name, VariableKind kind, Map<String, VariableKind> scope) {
    check(!scope.containsKey(name), "Đã có biến '%s', hãy đặt tên khác cho cột mà CALL { … } trả về", name);
    after.merge(name, kind, (first, second) -> first == second ? first : VariableKind.VALUE);
    added.add(name);
}
```

- **Dòng 80.** `merge` của `Map`: chưa có thì đặt, có rồi thì trộn với giá trị cũ.

### `NestedQuery.after`

Những biến có được sau khi chạy xong câu bên trong.

*Ai gọi: [`QueryPipeline.buildNested`](#querypipelinebuildnested).*

```java 85
Map<String, VariableKind> after() {
    return after;
}
```

### `NestedQuery.connectTo`

Nối mệnh đề sau vào. Chỉ làm được sau khi đã biết `after`.

*Ai gọi: [`QueryPipeline.buildNested`](#querypipelinebuildnested).*

```java 90
RowConsumer connectTo(RowConsumer following) {
    next = following;
    return this;
}
```

### `NestedQuery.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 18 chỗ khác.*

```java 95
@Override
public boolean row(Row row) {
    outer = row;
    wanted = true;
    for (int i = 0; i < parts.size(); i++) {
        if (wanted) {
            parts.get(i).row(row.only(visible.get(i)));
        }
        parts.get(i).end();
    }
    inner.forgetSentRows();
    return added.isEmpty() ? next.row(row) : wanted;
}
```

- **Dòng 95.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 96.** `public boolean row(Row row) {`: Dòng bên ngoài đang được xử lý, để ghép vào từng kết quả của câu bên trong.
- **Dòng 101.** `parts.get(i).row(row.only(visible.get(i)));`: Câu trong chỉ được thấy những biến đã khai báo.
- **Dòng 103.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.
- **Dòng 105.** [`QueryPipeline.forgetSentRows`](#querypipelineforgetsentrows): Để chạy lại câu nằm trong `CALL { … }` cho dòng sau.

### `NestedQuery.found`

Câu bên trong vừa đưa ra một dòng.

*Ai gọi: [`NestedQuery`](#nestedquery-tạo).*

```java 110
private boolean found(Row result) {
    if (!wanted) {
        return false;
    }
    Row row = outer;
    for (String name : added) {
        row = row.with(name, result.get(name));
    }
    wanted = next.row(row);
    return wanted;
}
```

- **Dòng 110.** `private boolean found(Row result) {`: Mảng một phần tử, vì lambda không sửa được biến thường.
- **Dòng 118.** `wanted = next.row(row);`: Vừa gán vừa trả về. Nhớ lại để các phần `UNION` sau khỏi chạy khi đã đủ.

### `NestedQuery.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 6 chỗ khác.*

```java 122
@Override
public void end() {
    next.end();
}
```

## `NextClause.java`

*Interface, 12 dòng, `query/cypher/run/NextClause.java`.*

Dựng phần còn lại của câu, khi đã biết mệnh đề đang dựng để lại những biến nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`VariableKind`](cu-phap.md#variablekindjava), [`RowConsumer`](#rowconsumerjava).

### Khai báo

```java 8
@FunctionalInterface
interface NextClause {
    /** @param scope tên và kiểu của những biến mà mệnh đề sau nhìn thấy */
    RowConsumer after(Map<String, VariableKind> scope);
}
```

- **Dòng 8.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 9.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 11.** `after`. Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild), [`QueryPipeline.buildNested`](#querypipelinebuildnested), [`ReadClauseBuilder.buildMatch`](#readclausebuilderbuildmatch), [`ReadClauseBuilder.buildUnwind`](#readclausebuilderbuildunwind), [`ReadClauseBuilder.buildListing`](#readclausebuilderbuildlisting), [`WriteClauseBuilder.buildCreate`](#writeclausebuilderbuildcreate) và 3 chỗ khác.

## `OperationRecorder.java`

*Lớp, 145 dòng, `query/cypher/run/OperationRecorder.java`.*

Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE. Người viết không hỏi câu chạy thế nào thì không ghi gì, và mọi hàm ở đây trả về null.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi), `UnaryOperator` (vào và ra cùng kiểu).

**Dùng của dự án:** [`RowConsumer`](#rowconsumerjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`ProfileMeter`](ke-hoach.md#profilemeterjava), [`Row`](gia-tri.md#rowjava), [`QueryPlan`](hop-dong.md#queryplanjava).

### Khai báo

```java 18
final class OperationRecorder {
    /** Đo từng bước, null khi câu không chạy bằng PROFILE. */
    private final ProfileMeter profileMeter;
    /** Nơi ghi các bước của phần đang dựng, null là không ghi. */
    private List<PlanOperation> operations;

    private OperationRecorder(ProfileMeter profileMeter, List<PlanOperation> operations) {
        this.profileMeter = profileMeter;
        this.operations = operations;
    }
```

### `OperationRecorder.recording`

*Ai gọi: [`Interpreter`](#interpreter-tạo).*

```java 29
static OperationRecorder recording(ProfileMeter profileMeter) {
    return new OperationRecorder(profileMeter, new ArrayList<>());
}
```

### `OperationRecorder.off`

*Ai gọi: [`Interpreter`](#interpreter-tạo), [`Interpreter.verify`](#interpreterverify), [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 33
static OperationRecorder off() {
    return new OperationRecorder(null, null);
}
```

### `OperationRecorder.inside`

Để ghi các bước của câu con vào bên trong bước này.

*Ai gọi: [`QueryPipeline.buildNested`](#querypipelinebuildnested).*

```java 38
OperationRecorder inside(PlanOperation operation) {
    return new OperationRecorder(profileMeter, operation == null ? null : operation.inner());
}
```

- **Dòng 39.** [`PlanOperation.inner`](ke-hoach.md#planoperationinner): Nơi ghi các bước của câu con nằm trong bước này.

### `OperationRecorder.isOn`

*Ai gọi: [`ClausePlanner.choose`](#clauseplannerchoose).*

```java 42
boolean isOn() {
    return operations != null;
}
```

### `OperationRecorder.add`

*Ai gọi: [`Interpreter.count`](#interpretercount), [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps), [`ProjectionBuilder.addShapeStep`](#projectionbuilderaddshapestep), [`ProjectionBuilder.addSortStep`](#projectionbuilderaddsortstep), [`QueryPipeline.build`](#querypipelinebuild), [`QueryPipeline.buildNested`](#querypipelinebuildnested) và 6 chỗ khác.*

```java 46
PlanOperation add(Kind kind, String detail, Double expected) {
    if (operations == null) {
        return null;
    }
    PlanOperation operation = new PlanOperation(kind, detail, expected);
    operations.add(operation);
    return operation;
}
```

### `OperationRecorder.addAll`

*Ai gọi: [`ClausePlanner.choose`](#clauseplannerchoose).*

```java 55
void addAll(List<PlanOperation> more) {
    operations.addAll(more);
}
```

### `OperationRecorder.clear`

*Ai gọi: [`Interpreter.count`](#interpretercount).*

```java 59
void clear() {
    if (operations != null) {
        operations.clear();
    }
}
```

### `OperationRecorder.within`

Dựng một phần mà các bước của nó nằm bên trong `operation`.

*Ai gọi: [`QueryPipeline.build`](#querypipelinebuild).*

```java 66
<T> T within(PlanOperation operation, Supplier<T> work) {
    if (operation == null) {
        return work.get();
    }
    List<PlanOperation> outside = operations;
    operations = operation.inner();
    try {
        return work.get();
    } finally {
        operations = outside;
    }
}
```

- **Dòng 71.** `operations = operation.inner();`: Tạm đổi chỗ ghi, làm xong trả lại trong `finally`.

### `OperationRecorder.expected`

Tới đây có khoảng bao nhiêu dòng.

*Ai gọi: [`ClausePlanner.choose`](#clauseplannerchoose), [`OperationRecorder.expectedAtMost`](#operationrecorderexpectedatmost), [`OperationRecorder.expectedAfterFilter`](#operationrecorderexpectedafterfilter), [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps), [`ProjectionBuilder.addShapeStep`](#projectionbuilderaddshapestep), [`ProjectionBuilder.addSortStep`](#projectionbuilderaddsortstep) và 5 chỗ khác.*

```java 80
Double expected() {
    return operations == null ? null : PlanOperation.last(operations, 1);
}
```

- **Dòng 81.** [`PlanOperation.last`](ke-hoach.md#planoperationlast): Bước cuối của danh sách này đưa ra khoảng bao nhiêu dòng.

### `OperationRecorder.expectedAtMost`

Tới đây có khoảng bao nhiêu dòng, nếu chỉ lấy nhiều nhất chừng này.

*Ai gọi: [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps).*

```java 85
Double expectedAtMost(long limit) {
    return operations == null ? null : Double.valueOf(Math.min(expected(), limit));
}
```

- **Dòng 86.** [`OperationRecorder.expected`](#operationrecorderexpected): Tới đây có khoảng bao nhiêu dòng.

### `OperationRecorder.expectedAfterFilter`

Một điều kiện lọc thì coi như bỏ đi một nửa.

*Ai gọi: [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps).*

```java 90
Double expectedAfterFilter() {
    return operations == null ? null : Double.valueOf(expected() / 2);
}
```

### `OperationRecorder.connect`

Nối một bước vào trước `next`. Đang đo thì bọc thêm một lớp ở hai đầu, để tính công cho đúng bước.

*Ai gọi: [`Interpreter.count`](#interpretercount), [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`QueryPipeline.buildNested`](#querypipelinebuildnested), [`ReadClauseBuilder.buildUnwind`](#readclausebuilderbuildunwind), [`ReadClauseBuilder.buildListing`](#readclausebuilderbuildlisting), [`WriteClauseBuilder.buildCreate`](#writeclausebuilderbuildcreate) và 3 chỗ khác.*

```java 95
RowConsumer connect(PlanOperation operation, RowConsumer next, UnaryOperator<RowConsumer> build) {
    if (profileMeter == null) {
        return build.apply(next);
    }
    return new MeasuredStep(operation, build.apply(new CountedRows(operation, next)));
}
```

### `OperationRecorder.show`

*Ai gọi: [`Interpreter.plan`](#interpreterplan).*

```java 102
QueryPlan show(boolean measured, List<QueryPlan.Advice> advice) {
    List<QueryPlan.Step> steps =
            operations.stream().map(operation -> operation.show(measured)).toList();
    return new QueryPlan(measured, steps, advice);
}
```

### `OperationRecorder.CountedRows`

Đếm những dòng mà một bước đưa ra.

```java 109
private record CountedRows(PlanOperation operation, RowConsumer next) implements RowConsumer {
```

- **Dòng 109.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).

### `OperationRecorder.CountedRows.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 18 chỗ khác.*

```java 110
@Override
public boolean row(Row row) {
    operation.out();
    return next.row(row);
}
```

- **Dòng 110.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 112.** [`PlanOperation.out`](ke-hoach.md#planoperationout): Vừa đưa ra một dòng.
- **Dòng 113.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.

### `OperationRecorder.CountedRows.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 6 chỗ khác.*

```java 116
@Override
public void end() {
    next.end();
}
```

- **Dòng 118.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `OperationRecorder.MeasuredStep`

Tính thời gian và số lần đọc cho bước này trong lúc nó làm.

```java 123
private final class MeasuredStep implements RowConsumer {
    private final PlanOperation operation;
    private final RowConsumer step;

    MeasuredStep(PlanOperation operation, RowConsumer step) {
        this.operation = operation;
        this.step = step;
    }
```

- **Dòng 123.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 124.** `operation`: [`PlanOperation`](ke-hoach.md#planoperationjava). Một bước của câu, để cho người dùng xem câu chạy thế nào.
- **Dòng 125.** `step`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.

### `OperationRecorder.MeasuredStep.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 18 chỗ khác.*

```java 132
@Override
public boolean row(Row row) {
    return profileMeter.in(operation, () -> step.row(row));
}
```

- **Dòng 134.** [`ProfileMeter.in`](ke-hoach.md#profilemeterin): Làm một việc và tính công cho `operation`, trừ những đoạn mà nó gọi sang bước khác.

### `OperationRecorder.MeasuredStep.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 6 chỗ khác.*

```java 137
@Override
public void end() {
    profileMeter.in(operation, () -> {
        step.end();
        return true;
    });
}
```

## `ParallelSegment.java`

*Lớp, 210 dòng, `query/cypher/run/ParallelSegment.java`.*

Một đoạn của câu mà nhiều luồng cùng làm được: từ lệnh đầu tới WITH hoặc RETURN đầu tiên phải gom các dòng lại một chỗ. Mỗi luồng làm trọn đoạn này với một phần dữ liệu (`BranchRunner`), rồi luồng chính ghép kết quả theo đúng thứ tự.

Luồng chính chạy `row`, `end`, `work` và `take`. Luồng giúp việc chỉ chạy `Helper`.

Phần khó nhất của module. Cho một câu chạy trên nhiều lõi mà kết quả **giống hệt** khi chạy một lõi.

Khó vì không biết trước việc nặng ở đâu: An có 3 bạn, Bình có 3 triệu bạn. Chia đều danh sách người thì một luồng gánh Bình, bảy luồng ngồi chơi. Cách làm ở đây là **ai rảnh thì người đang làm chia bớt**, tên gọi *work stealing* hay *work sharing*.

```text
Luồng 1 đang đi:   gốc ─ An ─ [Bình, Cúc, …]  ← đáy ngăn xếp: nhánh to
                              └ Dung ─ [Em, …] ← ngọn: nhánh nhỏ
Có luồng rảnh → cắt nhánh ở ĐÁY thành nhiều phần, để lên bàn
```

Chưa hiểu file này thì vẫn sửa được mọi phần khác. Đặt `graph.query.parallel=1` để tắt nó khi tìm lỗi. Tổ luồng và cái bàn nằm ở [`ParallelExecutor`](../execution/hop-dong.md#parallelexecutorjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`ParallelExecutor`](../execution/hop-dong.md#parallelexecutorjava), [`VariableKind`](cu-phap.md#variablekindjava), [`Aggregation`](#aggregationjava), [`RowConsumer`](#rowconsumerjava), [`Clause`](cu-phap.md#clausejava), [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 25
final class ParallelSegment implements RowConsumer, ParallelExecutor.Lead<List<Branch>, ParallelSegment.PartialResult> {
    /** Trong lúc tổ khác đang làm thì giữ lại nhiều nhất chừng này dòng để lát nữa chia. */
    private static final int MOST_WAITING = 64;
    /**
     * Cứ nhận được chừng này dòng thì gấp đôi cỡ của một phần: ít dòng thì chia nhỏ cho đều, nhiều dòng thì chia to cho
     * đỡ tốn công giao nhận.
     */
    private static final int DOUBLING = 32;
```

- **Dòng 25.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra); `ParallelExecutor.Lead<List<Branch>, ParallelSegment.PartialResult>`.
- **Dòng 42.** `lead`: [`QueryPipeline`](#querypipelinejava). Nối các mệnh đề của một câu thành chuỗi nơi nhận.
- **Dòng 43.** `clauses`: danh sách có thứ tự.
- **Dòng 44.** `scope`: bảng tra từ khóa ra giá trị.
- **Dòng 45.** `runner`: [`BranchRunner`](#branchrunnerjava). Làm các nhánh của một đoạn câu trên luồng đang chạy.
- **Dòng 46.** `serial`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.
- **Dòng 52.** `parallelExecutor`: [`ParallelExecutor`](../execution/hop-dong.md#parallelexecutorjava). Chạy một câu trên nhiều luồng mà kết quả y như trên một luồng (mẫu *Morsel-Driven Parallelism*).

### `ParallelSegment.PartialResult`

Kết quả của một phần việc.

- `groups`: các nhóm, khi mệnh đề cuối có hàm gộp; không thì null và kết quả là `rows`
- `held`: phần này đang chiếm chừng này chỗ ở nơi đếm chung

```java 40
record PartialResult(List<Row> rows, Map<Object, Aggregation.Group> groups, long held) {}
```

### `ParallelSegment (tạo)`

- `clauses`: các mệnh đề của đoạn, từ `startingAt`
- `first`: đoạn này đứng đầu câu

*Ai gọi: [`QueryPipeline.buildFrom`](#querypipelinebuildfrom).*

```java 64
ParallelSegment(QueryPipeline lead, List<Clause> clauses, Map<String, VariableKind> scope, boolean first) {
    this.lead = lead;
    this.clauses = clauses;
    this.scope = scope;
    this.runner = new BranchRunner(clauses);
    this.serial = lead.entry(clauses.getFirst());
    this.tail = lead.tail(clauses.getLast());
    // Đoạn phải xem hết mọi dòng thì chia việc không bao giờ làm thừa.
    this.alone = !first && !lead.projection(clauses.getLast()).needsEveryRow();
}
```

- **Dòng 69.** [`QueryPipeline.entry`](#querypipelineentry): Chỗ nhận những dòng đi vào mệnh đề này.
- **Dòng 70.** [`QueryPipeline.tail`](#querypipelinetail): Chỗ nhận những dòng đã tính xong các cột của mệnh đề này, hoặc chính `Aggregation` nếu nó có hàm gộp.
- **Dòng 72.** [`Projection.needsEveryRow`](#projectionneedseveryrow): Phải xem hết mọi dòng mới biết kết quả, hoặc nhiều dòng vào chỉ ra ít dòng.

### `ParallelSegment.startingAt`

Đoạn bắt đầu từ mệnh đề thứ `at`. Rỗng nếu đoạn không bắt đầu ở đó, hoặc không có gì đáng chia.

*Ai gọi: [`QueryPipeline.buildFrom`](#querypipelinebuildfrom).*

```java 76
static List<Clause> startingAt(List<Clause> clauses, int at) {
    if (at > 0 && !Projection.gathersRows(clauses.get(at - 1))) {
        return List.of();
    }
    int last = at;
    while (last < clauses.size() && !Projection.gathersRows(clauses.get(last))) {
        last++;
    }
    boolean searching = clauses.subList(at, last).stream()
            .anyMatch(clause -> clause instanceof Clause.Match match && !match.optional());
    return searching && last < clauses.size() ? clauses.subList(at, last + 1) : List.of();
}
```

- **Dòng 77.** Đoạn chỉ bắt đầu ở đầu câu hoặc ngay sau chỗ phải gom.

### `ParallelSegment.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 18 chỗ khác.*

```java 91
@Override
public boolean row(Row row) {
    if (enough) {
        return false;
    }
    enough = !(alone ? serial.row(row) : share(Branch.startOf(0, row)));
    return !enough;
}
```

- **Dòng 91.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 96.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa. [`ParallelSegment.share`](#parallelsegmentshare): Giao nhánh này cho tổ luồng. [`Branch.startOf`](#branchstartof): Bắt đầu mệnh đề này với dòng này.

### `ParallelSegment.share`

Giao nhánh này cho tổ luồng. Chưa có tổ thì giữ lại, đợi lâu quá thì tự làm.

*Ai gọi: [`ParallelSegment.row`](#parallelsegmentrow).*

```java 101
private boolean share(Branch branch) {
    if (parallelExecutor == null) {
        parallelExecutor = lead.hire(Helper::new, this);
    }
    waiting.add(branch);
    if (parallelExecutor != null) {
        return waiting.size() < batchSize || parallelExecutor.give(nextBatch());
    }
    if (waiting.size() < MOST_WAITING) {
        return true;
    }
    alone = true;
    return waiting.stream().allMatch(each -> runner.finish(lead, each));
}
```

- **Dòng 103.** [`QueryPipeline.hire`](#querypipelinehire): Mỗi lúc chỉ có một tổ.
- **Dòng 107.** [`ParallelExecutor.give`](../execution/hop-dong.md#parallelexecutorgive): Thêm một phần việc.
- **Dòng 109.** `if (waiting.size() < MOST_WAITING) {`: Tổ khác đang làm. Giữ tạm vài dòng, biết đâu lát nữa chia được.
- **Dòng 113.** `allMatch` của `Stream`: có phải tất cả đều thỏa không. [`BranchRunner.finish`](#branchrunnerfinish): Làm nhánh này một mạch tới hết đoạn.

### `ParallelSegment.nextBatch`

*Ai gọi: [`ParallelSegment.share`](#parallelsegmentshare).*

```java 116
private List<Branch> nextBatch() {
    List<Branch> batch = waiting;
    waiting = new ArrayList<>();
    batches++;
    if (batches % DOUBLING == 0 && batchSize < BranchRunner.MOST_BRANCHES) {
        batchSize *= 2;
    }
    return batch;
}
```

### `ParallelSegment.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 6 chỗ khác.*

```java 126
@Override
public void end() {
    // Tổ của đoạn trước đã nghỉ, nên những dòng giữ lại từ lúc đó giờ mới chia được.
    if (!enough && !alone && parallelExecutor == null && !waiting.isEmpty()) {
        parallelExecutor = lead.hire(Helper::new, this);
    }
    if (!enough && parallelExecutor != null) {
        parallelExecutor.finish(waiting.isEmpty() ? List.of() : List.of(waiting));
    }
    if (parallelExecutor != null) {
        lead.dismiss();
    }
    parallelExecutor = null;
    waiting = new ArrayList<>();
    enough = false;
    batchSize = 1;
    batches = 0;
    serial.end();
}
```

- **Dòng 133.** [`ParallelExecutor.finish`](../execution/hop-dong.md#parallelexecutorfinish): Thêm những phần việc cuối cùng, rồi làm cho xong tất cả.
- **Dòng 135.** `if (parallelExecutor != null) {`: Trả các luồng về trước khi chạy đoạn sau, để đoạn sau thuê lại được.
- **Dòng 143.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `ParallelSegment.work`

*Làm theo lời hứa của [`ParallelExecutor.Lead.work`](../execution/hop-dong.md#parallelexecutorlead). Ai gọi: [`ParallelExecutor.settle`](../execution/hop-dong.md#parallelexecutorsettle).*

```java 148
@Override
public boolean work(List<Branch> branches, ParallelExecutor.Desk<List<Branch>> desk) {
    return runner.run(lead, branches, desk);
}
```

- **Dòng 150.** [`BranchRunner.run`](#branchrunnerrun): Làm những nhánh này tới hết đoạn.

### `ParallelSegment.take`

Chỉ luồng chính gọi, theo đúng thứ tự các phần việc. Nhờ vậy không cần khóa.

*Làm theo lời hứa của [`ParallelExecutor.Lead.take`](../execution/hop-dong.md#parallelexecutorlead). Ai gọi: [`ParallelExecutor.settle`](../execution/hop-dong.md#parallelexecutorsettle).*

```java 153
@Override
public boolean take(PartialResult result) {
    held.addAndGet(-result.held);
    if (result.groups != null) {
        ((Aggregation) tail).merge(result.groups);
        return true;
    }
    for (Row row : result.rows) {
        if (!tail.row(row)) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 155.** `held.addAndGet(-result.held);`: Nhận về rồi thì trừ khỏi phần đang chờ ghép.
- **Dòng 157.** [`Aggregation.merge`](#aggregationmerge): Ghép thêm những nhóm mà luồng khác gom từ các dòng đứng ngay sau những dòng đã có ở đây.

### `ParallelSegment.Helper`

Đồ nghề của một luồng giúp việc, và những dòng nó đang gom.

```java 171
private final class Helper implements ParallelExecutor.Worker<List<Branch>, PartialResult> {
    private final QueryMemory memory = new QueryMemory(held);
    private final RetainedMemory retainedMemory = new RetainedMemory(memory);
    private final List<Row> rows = new ArrayList<>();
    private final QueryPipeline tools;
    private final RowConsumer last;
```

- **Dòng 171.** `implements`: `ParallelExecutor.Worker<List<Branch>, PartialResult>`.
- **Dòng 172.** `memory`: [`QueryMemory`](gia-tri.md#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 173.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.

### `ParallelSegment.Helper (tạo)`

*Ai gọi: [`ParallelSegment.share`](#parallelsegmentshare), [`ParallelSegment.end`](#parallelsegmentend).*

```java 178
Helper(LimitedGraphSession view) {
    this.tools = lead.forHelper(view, memory, clauses, scope, this::keep);
    this.last = tools.entry(clauses.getLast());
}
```

- **Dòng 179.** [`QueryPipeline.forHelper`](#querypipelineforhelper): Cho một luồng giúp việc làm một đoạn của câu.

### `ParallelSegment.Helper.keep`

*Ai gọi: [`ParallelSegment.Helper`](#parallelsegmenthelper-tạo).*

```java 183
private boolean keep(Row row) {
    retainedMemory.row(row);
    return rows.add(row);
}
```

- **Dòng 184.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.

### `ParallelSegment.Helper.work`

Dựng đồ nghề cho một luồng: có ống riêng, bộ nhớ đếm riêng, nhưng cùng kế hoạch.

*Làm theo lời hứa của [`ParallelExecutor.Worker.work`](../execution/hop-dong.md#parallelexecutorworker). Ai gọi: [`ParallelExecutor.help`](../execution/hop-dong.md#parallelexecutorhelp).*

```java 188
@Override
public PartialResult work(List<Branch> branches, ParallelExecutor.Desk<List<Branch>> desk) {
    try {
        runner.run(tools, branches, desk);
        return handOver();
    } catch (RuntimeException | StackOverflowError e) {
        memory.forget();
        throw e;
    }
}
```

- **Dòng 193.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 194.** `memory.forget();`: Lỗi giữa chừng thì trả lại phần bộ nhớ đã đếm, rồi ném lỗi tiếp.

### `ParallelSegment.Helper.handOver`

*Ai gọi: [`ParallelSegment.Helper.work`](#parallelsegmenthelperwork).*

```java 199
private PartialResult handOver() {
    if (last instanceof Aggregation aggregation) {
        return new PartialResult(List.of(), aggregation.release(), memory.handOver());
    }
    last.end();
    List<Row> all = List.copyOf(rows);
    rows.clear();
    retainedMemory.handOver();
    return new PartialResult(all, null, memory.handOver());
}
```

- **Dòng 200.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 201.** [`Aggregation.release`](#aggregationrelease): Lấy ra những nhóm đã gom được để giao cho luồng khác, còn mình thì trở về như lúc đầu. [`QueryMemory.handOver`](gia-tri.md#querymemoryhandover): Giao mọi thứ đang giữ cho luồng khác.
- **Dòng 206.** [`RetainedMemory.handOver`](gia-tri.md#retainedmemoryhandover): Những thứ đang giữ đã giao cho bên khác, họ tự tính tiếp.

### `ParallelSegment.lead`

```java 42
private final QueryPipeline lead;
```

### `ParallelSegment.clauses`

```java 43
private final List<Clause> clauses;
```

### `ParallelSegment.scope`

```java 44
private final Map<String, VariableKind> scope;
```

### `ParallelSegment.runner`

```java 45
private final BranchRunner runner;
```

### `ParallelSegment.serial`

```java 46
private final RowConsumer serial;
```

### `ParallelSegment.tail`

```java 47
private final RowConsumer tail;
```

### `ParallelSegment.held`

```java 49
private final AtomicLong held = new AtomicLong();
```

### `ParallelSegment.waiting`

```java 51
private List<Branch> waiting = new ArrayList<>();
```

### `ParallelSegment.parallelExecutor`

```java 52
private ParallelExecutor<List<Branch>, PartialResult> parallelExecutor;
```

### `ParallelSegment.alone`

```java 54
private boolean alone;
```

- **Dòng 54.** `private boolean alone;`: Ít dữ liệu thì chia việc tốn hơn làm luôn.

### `ParallelSegment.enough`

```java 56
private boolean enough;
```

### `ParallelSegment.batchSize`

```java 57
private int batchSize = 1;
```

### `ParallelSegment.batches`

```java 58
private int batches;
```

## `Projection.java`

*Record, 64 dòng, `query/cypher/run/Projection.java`.*

Một mệnh đề WITH hoặc RETURN đã kiểm tra xong, sẵn sàng để chạy.

Một `WITH` hay `RETURN` sau khi đã phân tích, chỉ còn dữ liệu để chạy. Tách khỏi [`Interpreter`](#interpreterjava) để luồng giúp việc dùng lại.

- `columns`: các cột mà mệnh đề này đưa ra
- `sortColumns`: những cột ẩn chỉ để xếp thứ tự, xếp xong thì bỏ
- `grouped`: có hàm gộp
- `wide`: ORDER BY dùng được cả những biến không có trong cột nào
- `order`: các biểu thức để xếp, viết theo tên cột
- `needed`: chỉ những dòng đứng trong chừng này mới có thể được dùng
- `where`: null là không có

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

**Dùng của dự án:** [`AggregateCalls`](cu-phap.md#aggregatecallsjava), [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava), [`Clause`](cu-phap.md#clausejava), [`Clause.Column`](cu-phap.md#clausejava), [`Clause.Order`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 23
record Projection(
        List<Column> columns,
        List<Column> sortColumns,
        boolean grouped,
        boolean distinct,
        boolean wide,
        List<Order> order,
        long needed,
        Expr where) {
```

### `Projection.gathersRows`

Làm tới mệnh đề này thì phải gom các dòng lại một chỗ: nó gộp, xếp, bỏ trùng, đếm dòng, hoặc trả kết quả.

*Ai gọi: [`ParallelSegment.startingAt`](#parallelsegmentstartingat).*

```java 33
static boolean gathersRows(Clause clause) {
    return clause instanceof Clause.Project project
            && (project.returning()
                    || project.distinct()
                    || !project.order().isEmpty()
                    || project.skip() != null
                    || project.limit() != null
                    || hasAggregate(project.columns()));
}
```

### `Projection.hasAggregate`

*Ai gọi: [`Projection.gathersRows`](#projectiongathersrows), [`ProjectionBuilder.describe`](#projectionbuilderdescribe), [`ProjectionBuilder.sortColumnsOf`](#projectionbuildersortcolumnsof).*

```java 43
static boolean hasAggregate(List<Column> columns) {
    return columns.stream().anyMatch(column -> AggregateCalls.isIn(column.value()));
}
```

### `Projection.names`

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild), [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper).*

```java 47
List<String> names() {
    return columns.stream().map(Column::name).toList();
}
```

### `Projection.needsEveryRow`

Phải xem hết mọi dòng mới biết kết quả, hoặc nhiều dòng vào chỉ ra ít dòng.

*Ai gọi: [`ParallelSegment`](#parallelsegment-tạo).*

```java 52
boolean needsEveryRow() {
    return grouped || distinct || !order.isEmpty();
}
```

### `Projection.shape`

Tính các cột từ một dòng, khi không có hàm gộp.

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren), [`ProjectionBuilder.shape`](#projectionbuildershape).*

```java 57
Row shape(ExpressionEvaluator evaluator, Row row) {
    Row result = wide ? row : Row.EMPTY;
    for (Column column : columns) {
        result = result.with(column.name(), evaluator.value(column.value(), row));
    }
    return result;
}
```

## `ProjectionBuilder.java`

*Lớp, 332 dòng, `query/cypher/run/ProjectionBuilder.java`.*

Dựng WITH và RETURN. Mỗi dòng đi qua: gộp hoặc tính cột → DISTINCT → ORDER BY → SKIP, LIMIT → WHERE → mệnh đề sau.

Đường đi khi đọc code: `build` kiểm tra mệnh đề rồi gom mọi thứ cần biết vào `Projection`; `addSteps` ghi các bước để người dùng xem; `connect` nối các nơi nhận.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`AggregateCalls`](cu-phap.md#aggregatecallsjava), [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`VariableKind`](cu-phap.md#variablekindjava), [`Aggregation`](#aggregationjava), [`DistinctRows`](#distinctrowsjava), [`EachRow`](#eachrowjava), [`ResultSender`](#resultsenderjava), [`RowConsumer`](#rowconsumerjava), [`SkipLimit`](#skiplimitjava), [`Sorting`](#sortingjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`Clause`](cu-phap.md#clausejava), [`Clause.Column`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`Pattern`](cu-phap.md#patternjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 39
final class ProjectionBuilder {
```

- **Dòng 76.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 77.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.
- **Dòng 78.** `checker`: [`SemanticChecker`](cu-phap.md#semanticcheckerjava). Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ.
- **Dòng 79.** `resultSender`: [`ResultSender`](#resultsenderjava). Đưa các dòng của RETURN cho bên hỏi.

### `ProjectionBuilder.Stage`

Kết quả của việc dựng một mệnh đề.

- `entry`: nơi nhận những dòng đi vào mệnh đề
- `tail`: nơi nhận những dòng đã tính xong các cột, hoặc chính `Aggregation` nếu mệnh đề có hàm gộp
- `columns`: tên và kiểu của các cột đưa ra

```java 47
record Stage(RowConsumer entry, RowConsumer tail, Map<String, VariableKind> columns) {}
```

### `ProjectionBuilder.Window`

SKIP và LIMIT của mệnh đề. Không viết LIMIT thì `limit` là số lớn nhất.

- `written`: mệnh đề có viết ít nhất một trong hai

```java 54
private record Window(boolean written, long skip, long limit) {
```

### `ProjectionBuilder.Window.needed`

Số dòng phải có để đủ cho cả phần bỏ đi và phần lấy, khi bên sau chỉ dùng tới `most` dòng.

*Ai gọi: [`ProjectionBuilder.describe`](#projectionbuilderdescribe).*

```java 56
long needed(long most) {
    long taken = Math.min(limit, most);
    return taken > Long.MAX_VALUE - skip ? Long.MAX_VALUE : skip + taken;
}
```

- **Dòng 57.** `long taken = Math.min(limit, most);`: `skip + limit` có thể tràn thành số âm, nên kiểm trước bằng phép trừ.

### `ProjectionBuilder.Window.text`

*Ai gọi: [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps).*

```java 61
String text() {
    return Stream.of(skip == 0 ? null : "SKIP " + skip, limit == Long.MAX_VALUE ? null : "LIMIT " + limit)
            .filter(part -> part != null)
            .collect(Collectors.joining(" "));
}
```

- **Dòng 63.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 64.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `ProjectionBuilder.Steps`

Các bước để người dùng xem. Bước nào mệnh đề không có thì null.

```java 69
private record Steps(
        PlanOperation shape,
        PlanOperation distinct,
        PlanOperation sort,
        PlanOperation window,
        PlanOperation filter) {}
```

### `ProjectionBuilder (tạo)`

*Ai gọi: [`QueryPipeline`](#querypipeline-tạo).*

```java 83
ProjectionBuilder(QueryContext context, OperationRecorder operations, ResultSender resultSender, long mostResults) {
    this.context = context;
    this.operations = operations;
    this.checker = context.checker();
    this.resultSender = resultSender;
    this.mostResults = mostResults;
}
```

### `ProjectionBuilder.build`

*Ai gọi: [`QueryPipeline.buildProjection`](#querypipelinebuildprojection).*

```java 91
Stage build(Clause.Project project, Map<String, VariableKind> scope, NextClause next) {
    List<Column> columns = columnsOf(project, scope);
    Map<String, VariableKind> after = kindsOf(columns, scope);
    if (project.where() != null) {
        checker.verify(project.where(), after);
    }
    Window window = new Window(
            project.skip() != null || project.limit() != null,
            project.skip() == null ? 0 : constant("SKIP", project.skip()),
            project.limit() == null ? Long.MAX_VALUE : constant("LIMIT", project.limit()));
    Projection projection = describe(project, columns, window, scope, after);
    context.projections().putIfAbsent(project, projection);
    Steps steps = addSteps(project, projection, window);
    List<String> names = projection.names();
    RowConsumer last = project.returning() ? row -> resultSender.send(names, row) : next.after(after);
    return connect(projection, window, steps, last, after);
}
```

- **Dòng 92.** [`ProjectionBuilder.columnsOf`](#projectionbuildercolumnsof): Các cột được viết ra, cộng thêm mọi biến đang có nếu viết dấu *.
- **Dòng 95.** [`SemanticChecker.verify`](cu-phap.md#semanticcheckerverify): Kiểm tra một biểu thức không được chứa hàm gộp.
- **Dòng 102.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.
- **Dòng 106.** [`ProjectionBuilder.connect`](#projectionbuilderconnect): Nối ngược từ cuối về đầu: nơi nhận nào cũng phải biết nơi đứng sau nó.

### `ProjectionBuilder.columnsOf`

Các cột được viết ra, cộng thêm mọi biến đang có nếu viết dấu *.

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 112
private List<Column> columnsOf(Clause.Project project, Map<String, VariableKind> scope) {
    List<Column> columns = new ArrayList<>();
    if (project.everything()) {
        scope.keySet().stream()
                .filter(Pattern::named)
                .forEach(name -> columns.add(new Column(name, new Expr.Variable(name))));
        check(!columns.isEmpty(), "Chưa có biến nào để lấy bằng dấu *");
    }
    columns.addAll(project.columns());
    columns.forEach(column -> checker.verify(column.value(), scope, true));
    return List.copyOf(columns);
}
```

- **Dòng 117.** `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 118.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `ProjectionBuilder.kindsOf`

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 125
private static Map<String, VariableKind> kindsOf(List<Column> columns, Map<String, VariableKind> scope) {
    Map<String, VariableKind> kinds = new LinkedHashMap<>();
    for (Column column : columns) {
        VariableKind kind =
                column.value() instanceof Expr.Variable(String name) ? scope.get(name) : VariableKind.VALUE;
        check(
                kinds.put(column.name(), kind) == null,
                "Có hai cột cùng tên '%s', hãy đặt tên khác bằng AS",
                column.name());
    }
    return kinds;
}
```

### `ProjectionBuilder.constant`

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 138
private long constant(String word, Expr expr) {
    check(ExprVariables.of(expr).isEmpty(), "%s phải là một số cố định", word);
    checker.verify(expr, Map.of());
    if (context.evaluator().value(expr, Row.EMPTY) instanceof Long number && number >= 0) {
        return number;
    }
    throw bad("%s phải là số nguyên không âm", word);
}
```

- **Dòng 139.** [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.

### `ProjectionBuilder.describe`

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 147
private Projection describe(
        Clause.Project project,
        List<Column> columns,
        Window window,
        Map<String, VariableKind> scope,
        Map<String, VariableKind> after) {
    List<Column> sortColumns = sortColumnsOf(project, columns, scope);
    boolean grouped = Projection.hasAggregate(columns) || !sortColumns.isEmpty();
    // Khi mỗi dòng ra ứng với đúng một dòng vào thì ORDER BY dùng được cả những biến không có trong cột nào.
    boolean wide = !project.order().isEmpty() && !grouped && !project.distinct();
    Map<String, VariableKind> sortable = new LinkedHashMap<>(wide ? scope : Map.of());
    sortable.putAll(after);
    sortColumns.forEach(column -> sortable.put(column.name(), VariableKind.VALUE));
    Map<Expr, String> names = namesForOrder(join(columns, sortColumns));
    List<Clause.Order> order = project.order().stream()
            .map(by -> new Clause.Order(orderValue(by.value().withNames(names), scope, sortable), by.descending()))
            .toList();
    return new Projection(
            columns,
            sortColumns,
            grouped,
            project.distinct(),
            wide,
            order,
            window.needed(project.returning() ? mostResults : Long.MAX_VALUE),
            project.where());
}
```

- **Dòng 153.** [`ProjectionBuilder.sortColumnsOf`](#projectionbuildersortcolumnsof): ORDER BY dùng được cả hàm gộp không có trong cột nào (chuẩn openCypher bắt đưa ra thành cột), nên tính thêm nó thành cột ẩn, xếp xong thì bỏ.
- **Dòng 156.** `RETURN a.ten ORDER BY a.tuoi`: xếp theo thứ không đưa ra. Chỉ hợp lệ khi không gộp.
- **Dòng 160.** [`ProjectionBuilder.namesForOrder`](#projectionbuildernamesfororder): Biểu thức nào của ORDER BY trùng với một cột thì xếp theo cột đó, khỏi tính lại.
- **Dòng 162.** [`Expr.withNames`](cu-phap.md#exprwithnames): Biểu thức nào có trong `names` thì đổi thành biến mang tên đó, kể cả khi nó nằm bên trong.
- **Dòng 171.** [`ProjectionBuilder.Window.needed`](#projectionbuilderwindowneeded): Số dòng phải có để đủ cho cả phần bỏ đi và phần lấy, khi bên sau chỉ dùng tới `most` dòng.

### `ProjectionBuilder.sortColumnsOf`

ORDER BY dùng được cả hàm gộp không có trong cột nào (chuẩn openCypher bắt đưa ra thành cột), nên tính thêm nó thành cột ẩn, xếp xong thì bỏ. Riêng DISTINCT trên một cột gộp thì không: nhiều nhóm nhập làm một, không biết xếp theo nhóm nào.

*Ai gọi: [`ProjectionBuilder.describe`](#projectionbuilderdescribe).*

```java 180
private List<Column> sortColumnsOf(Clause.Project project, List<Column> columns, Map<String, VariableKind> scope) {
    if (project.distinct() && Projection.hasAggregate(columns)) {
        return List.of();
    }
    List<Column> hidden = new ArrayList<>();
    project.order().stream()
            .flatMap(order -> AggregateCalls.of(order.value()).stream())
            .distinct()
            .filter(call ->
                    columns.stream().noneMatch(column -> column.value().equals(call)))
            .forEach(call -> {
                checker.verify(call, scope, true);
                hidden.add(new Column(Pattern.hidden("xếp " + (columns.size() + hidden.size())), call));
            });
    return List.copyOf(hidden);
}
```

- **Dòng 186.** [`AggregateCalls.of`](cu-phap.md#aggregatecallsof): Mọi lần gọi hàm gộp trong một biểu thức.
- **Dòng 187.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 189.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `ProjectionBuilder.namesForOrder`

Biểu thức nào của ORDER BY trùng với một cột thì xếp theo cột đó, khỏi tính lại.

*Ai gọi: [`ProjectionBuilder.describe`](#projectionbuilderdescribe).*

```java 198
private static Map<Expr, String> namesForOrder(List<Column> columns) {
    Map<Expr, String> names = new LinkedHashMap<>();
    columns.stream()
            .filter(column -> keepsMeaning(column, columns))
            .forEach(column -> names.putIfAbsent(column.value(), column.name()));
    return names;
}
```

- **Dòng 201.** [`ProjectionBuilder.keepsMeaning`](#projectionbuilderkeepsmeaning): Biểu thức của cột này viết lại ở ORDER BY thì có còn nói về cùng một thứ không.

### `ProjectionBuilder.keepsMeaning`

Biểu thức của cột này viết lại ở ORDER BY thì có còn nói về cùng một thứ không. `RETURN a AS b, b AS a ORDER BY a` là xếp theo cột `a` mới, tức là `b` cũ.

*Ai gọi: [`ProjectionBuilder.namesForOrder`](#projectionbuildernamesfororder).*

```java 210
private static boolean keepsMeaning(Column column, List<Column> columns) {
    if (AggregateCalls.isIn(column.value())) {
        return true;
    }
    Set<String> variables = ExprVariables.of(column.value());
    return columns.stream()
            .allMatch(other -> other == column
                    || !variables.contains(other.name())
                    || other.value().equals(new Expr.Variable(other.name())));
}
```

- **Dòng 218.** `other.value().equals(new Expr.Variable(other.name()))`: Trường hợp đặc biệt: hai cột đổi tên cho nhau. Lỗi này từng có thật và chỉ lộ ra khi rà lại.

### `ProjectionBuilder.orderValue`

- `sortable`: những tên mà ORDER BY được dùng

*Ai gọi: [`ProjectionBuilder.describe`](#projectionbuilderdescribe).*

```java 222
private Expr orderValue(Expr value, Map<String, VariableKind> scope, Map<String, VariableKind> sortable) {
    for (String name : ExprVariables.of(value)) {
        check(
                sortable.containsKey(name) || !scope.containsKey(name),
                "Khi có DISTINCT hoặc hàm gộp, ORDER BY chỉ dùng được các cột đã đưa ra, không dùng được '%s'",
                name);
    }
    checker.verify(value, sortable);
    return value;
}
```

### `ProjectionBuilder.addSteps`

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 235
private Steps addSteps(Clause.Project project, Projection projection, Window window) {
    return new Steps(
            addShapeStep(project, projection),
            projection.distinct() ? operations.add(Kind.DISTINCT, null, operations.expected()) : null,
            project.order().isEmpty() ? null : addSortStep(project),
            window.written()
                    ? operations.add(Kind.LIMIT, window.text(), operations.expectedAtMost(window.limit()))
                    : null,
            project.where() == null
                    ? null
                    : operations.add(Kind.FILTER, ExprText.of(project.where()), operations.expectedAfterFilter()));
}
```

- **Dòng 238.** [`OperationRecorder.expected`](#operationrecorderexpected): Tới đây có khoảng bao nhiêu dòng.
- **Dòng 241.** [`OperationRecorder.expectedAtMost`](#operationrecorderexpectedatmost): Tới đây có khoảng bao nhiêu dòng, nếu chỉ lấy nhiều nhất chừng này.
- **Dòng 245.** [`OperationRecorder.expectedAfterFilter`](#operationrecorderexpectedafterfilter): Một điều kiện lọc thì coi như bỏ đi một nửa.

### `ProjectionBuilder.addShapeStep`

*Ai gọi: [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps).*

```java 248
private PlanOperation addShapeStep(Clause.Project project, Projection projection) {
    String detail = ExprText.of(projection.columns());
    if (projection.grouped()) {
        boolean oneRow = projection.columns().stream().allMatch(column -> AggregateCalls.isIn(column.value()));
        return operations.add(Kind.GROUP, detail, oneRow ? Double.valueOf(1) : operations.expected());
    }
    return operations.add(project.returning() ? Kind.RETURN : Kind.PROJECT, detail, operations.expected());
}
```

### `ProjectionBuilder.addSortStep`

*Ai gọi: [`ProjectionBuilder.addSteps`](#projectionbuilderaddsteps).*

```java 257
private PlanOperation addSortStep(Clause.Project project) {
    String detail = project.order().stream()
            .map(order -> ExprText.of(order.value()) + (order.descending() ? " DESC" : ""))
            .collect(Collectors.joining(", "));
    return operations.add(project.limit() == null ? Kind.SORT : Kind.TOP, detail, operations.expected());
}
```

### `ProjectionBuilder.connect`

Nối ngược từ cuối về đầu: nơi nhận nào cũng phải biết nơi đứng sau nó.

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 267
private Stage connect(
        Projection projection, Window window, Steps steps, RowConsumer last, Map<String, VariableKind> columns) {
    RowConsumer consumer = last;
    if (projection.where() != null) {
        consumer = operations.connect(steps.filter(), consumer, to -> filter(projection.where(), to));
    }
    if (window.written()) {
        consumer = operations.connect(
                steps.window(), consumer, to -> new SkipLimit(window.skip(), window.limit(), to));
    }
    if (!projection.order().isEmpty()) {
        if (projection.wide() || !projection.sortColumns().isEmpty()) {
            List<String> names = projection.names();
            consumer = new EachRow(context.memory(), (row, out) -> out.row(row.only(names)), consumer);
        }
        consumer = operations.connect(steps.sort(), consumer, to -> sort(projection, to));
    }
    if (projection.distinct()) {
        consumer = operations.connect(
                steps.distinct(), consumer, to -> new DistinctRows(context.memory(), projection.names(), to));
    }
    RowConsumer entry = operations.connect(steps.shape(), consumer, to -> shape(projection, to));
    return new Stage(entry, projection.grouped() ? entry : consumer, columns);
}
```

- **Dòng 271.** [`OperationRecorder.connect`](#operationrecorderconnect): Nối một bước vào trước `next`.
- **Dòng 280.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa. [`Row.only`](gia-tri.md#rowonly): Chỉ giữ những biến này.

### `ProjectionBuilder.connectForHelper`

Phần của mệnh đề này mà mỗi luồng giúp việc tự làm được với các dòng của mình, còn lại để luồng chính làm khi ghép.

- `last`: nhận các dòng đã làm xong, khi mệnh đề không có hàm gộp

*Ai gọi: [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 298
RowConsumer connectForHelper(Projection projection, RowConsumer last) {
    if (projection.grouped()) {
        return shape(projection, last);
    }
    RowConsumer consumer =
            projection.needed() == Long.MAX_VALUE ? last : new SkipLimit(0, projection.needed(), last);
    if (!projection.order().isEmpty()) {
        consumer = sort(projection, consumer);
    }
    if (projection.distinct()) {
        consumer = new DistinctRows(context.memory(), projection.names(), consumer);
    }
    return shape(projection, consumer);
}
```

### `ProjectionBuilder.shape`

*Ai gọi: [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper).*

```java 313
private RowConsumer shape(Projection projection, RowConsumer to) {
    if (projection.grouped()) {
        List<Column> all = join(projection.columns(), projection.sortColumns());
        return new Aggregation(context.evaluator(), context.memory(), all, to);
    }
    return new EachRow(context.memory(), (row, out) -> out.row(projection.shape(context.evaluator(), row)), to);
}
```

- **Dòng 318.** [`Projection.shape`](#projectionshape): Tính các cột từ một dòng, khi không có hàm gộp.

### `ProjectionBuilder.sort`

*Ai gọi: [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper).*

```java 321
private RowConsumer sort(Projection projection, RowConsumer to) {
    return new Sorting(context.evaluator(), context.memory(), projection.order(), projection.needed(), to);
}
```

### `ProjectionBuilder.filter`

Được gọi sau mỗi bước: điều kiện nào vừa đủ biến thì kiểm luôn. Loại sớm một dòng là bớt mọi việc phía sau của dòng đó.

*Ai gọi: [`ProjectionBuilder.connect`](#projectionbuilderconnect).*

```java 325
private RowConsumer filter(Expr where, RowConsumer to) {
    return new EachRow(context.memory(), (row, out) -> !context.evaluator().test(where, row) || out.row(row), to);
}
```

- **Dòng 326.** [`Evaluator.test`](gia-tri.md#evaluatortest): Điều kiện có đúng không.

### `ProjectionBuilder.join`

*Ai gọi: [`ProjectionBuilder.describe`](#projectionbuilderdescribe), [`ProjectionBuilder.shape`](#projectionbuildershape).*

```java 329
private static List<Column> join(List<Column> first, List<Column> second) {
    return Stream.concat(first.stream(), second.stream()).toList();
}
```

- **Dòng 330.** `concat` của `Stream`: nối hai dòng phần tử.

### `ProjectionBuilder.context`

```java 76
private final QueryContext context;
```

### `ProjectionBuilder.operations`

```java 77
private final OperationRecorder operations;
```

### `ProjectionBuilder.checker`

```java 78
private final SemanticChecker checker;
```

### `ProjectionBuilder.resultSender`

```java 79
private final ResultSender resultSender;
```

### `ProjectionBuilder.mostResults`

```java 81
private final long mostResults;
```

## `QueryContext.java`

*Record, 56 dòng, `query/cypher/run/QueryContext.java`.*

Đồ nghề chung của một câu đang chạy. Câu nằm trong `CALL { … }` dùng chung bộ này với câu bên ngoài. Mỗi luồng giúp việc có bộ riêng, nhưng theo đúng những gì luồng chính đã chọn.

- `plans`: cách tìm đã chọn cho từng mệnh đề
- `projections`: những WITH và RETURN đã dựng

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `IdentityHashMap` (bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`Evaluator`](gia-tri.md#evaluatorjava), [`PatternMatcher`](tim-mau.md#patternmatcherjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`ProfileMeter`](ke-hoach.md#profilemeterjava), [`Clause`](cu-phap.md#clausejava), [`QueryMemory`](gia-tri.md#querymemoryjava).

### Khai báo

```java 21
record QueryContext(
        LimitedGraphSession data,
        Evaluator evaluator,
        SemanticChecker checker,
        WriteClauses writeClauses,
        boolean writing,
        Map<Clause, MatchPlan> plans,
        Map<Clause, Projection> projections) {
```

### `QueryContext.of`

- `profileMeter`: đo từng bước, null là không cần

*Ai gọi: [`Interpreter`](#interpreter-tạo), [`Interpreter.verify`](#interpreterverify).*

```java 31
static QueryContext of(LimitedGraphSession data, boolean writing, ProfileMeter profileMeter) {
    Evaluator evaluator = new Evaluator(data, profileMeter);
    return new QueryContext(
            data,
            evaluator,
            new SemanticChecker(data.schema()),
            new WriteClauses(data, evaluator),
            writing,
            new IdentityHashMap<>(),
            new IdentityHashMap<>());
}
```

### `QueryContext.forHelper`

Cho một luồng giúp việc.

*Ai gọi: [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 44
QueryContext forHelper(LimitedGraphSession view, QueryMemory memory) {
    Evaluator own = new Evaluator(evaluator, view, memory);
    return new QueryContext(view, own, checker, writeClauses, false, plans, projections);
}
```

- **Dòng 45.** [`Evaluator`](gia-tri.md#evaluator-tạo-2): Cho một luồng giúp việc: cùng thời điểm và cùng kế hoạch với luồng chính, nhưng đọc dữ liệu bằng phần của mình.

### `QueryContext.matcher`

*Ai gọi: [`BranchRunner.splitter`](#branchrunnersplitter), [`ClausePlanner.choose`](#clauseplannerchoose), [`Interpreter.plan`](#interpreterplan), [`ReadClauseBuilder.buildMatch`](#readclausebuilderbuildmatch), [`ReadClauseBuilder.matchOptional`](#readclausebuildermatchoptional), [`WriteClauseBuilder.find`](#writeclausebuilderfind).*

```java 49
PatternMatcher matcher() {
    return evaluator.matcher();
}
```

### `QueryContext.memory`

*Ai gọi: [`Interpreter.count`](#interpretercount), [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper), [`ProjectionBuilder.shape`](#projectionbuildershape), [`ProjectionBuilder.sort`](#projectionbuildersort), [`ProjectionBuilder.filter`](#projectionbuilderfilter) và 10 chỗ khác.*

```java 53
QueryMemory memory() {
    return evaluator.memory();
}
```

## `QueryPipeline.java`

*Lớp, 247 dòng, `query/cypher/run/QueryPipeline.java`.*

Nối các mệnh đề của một câu thành chuỗi nơi nhận. Mỗi mệnh đề nhận từng dòng, xử lý rồi đẩy ngay cho mệnh đề sau, nên câu đọc không giữ kết quả giữa chừng trong bộ nhớ. Câu có ghi thì ngược lại: mỗi mệnh đề chạy xong hết rồi mới tới mệnh đề sau, để lệnh tìm không nhìn thấy những gì mà lệnh ghi đứng sau nó đang ghi dở.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `IdentityHashMap` (bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`ParallelExecutor`](../execution/hop-dong.md#parallelexecutorjava), [`VariableKind`](cu-phap.md#variablekindjava), [`Aggregation`](#aggregationjava), [`AllRows`](#allrowsjava), [`ResultSender`](#resultsenderjava), [`RowConsumer`](#rowconsumerjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`Clause`](cu-phap.md#clausejava), [`QueryMemory`](gia-tri.md#querymemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 30
final class QueryPipeline {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ResultSender resultSender;
    private final long mostResults;
    /** Có chia việc cho nhiều luồng không. */
    private final boolean parallel;

    private final ReadClauseBuilder readClauses;
    private final WriteClauseBuilder writeClauses;
    private final ProjectionBuilder projections;

    /** Các cột mà mỗi phần của câu trả về. */
    private final List<Map<String, VariableKind>> returned = new ArrayList<>();
    /** Chỗ vào của từng mệnh đề ngoài cùng. */
    private final Map<Clause, RowConsumer> entries = new IdentityHashMap<>();
    /** Phần còn lại của WITH, RETURN sau khi đã tính các cột. */
    private final Map<Clause, RowConsumer> tails = new IdentityHashMap<>();
    /** Tổ luồng đang giúp câu này, null là không có. */
    private ParallelExecutor<?, ?> parallelExecutor;
```

- **Dòng 31.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 32.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.
- **Dòng 33.** `resultSender`: [`ResultSender`](#resultsenderjava). Đưa các dòng của RETURN cho bên hỏi.
- **Dòng 38.** `readClauses`: [`ReadClauseBuilder`](#readclausebuilderjava). Dựng những mệnh đề chỉ đọc: MATCH, UNWIND và các lệnh `CALL db.…` liệt kê tên.
- **Dòng 39.** `writeClauses`: [`WriteClauseBuilder`](#writeclausebuilderjava). Dựng những mệnh đề ghi: CREATE, MERGE, SET, DELETE.
- **Dòng 40.** `projections`: [`ProjectionBuilder`](#projectionbuilderjava). Dựng WITH và RETURN.

### `QueryPipeline (tạo)`

- `mostResults`: câu trả về nhiều dòng hơn thế này thì phần thừa chắc chắn bị bỏ

*Ai gọi: [`QueryPipeline.of`](#querypipelineof), [`QueryPipeline.nested`](#querypipelinenested), [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 52
private QueryPipeline(
        QueryContext context,
        OperationRecorder operations,
        ResultSender resultSender,
        long mostResults,
        boolean parallel) {
    this.context = context;
    this.operations = operations;
    this.resultSender = resultSender;
    this.mostResults = mostResults;
    this.parallel = parallel;
    ClausePlanner planner = new ClausePlanner(context, operations);
    this.readClauses = new ReadClauseBuilder(context, operations, planner);
    this.writeClauses = new WriteClauseBuilder(context, operations, planner);
    this.projections = new ProjectionBuilder(context, operations, resultSender, mostResults);
}
```

### `QueryPipeline.of`

Cho cả câu.

- `results`: nơi nhận các dòng mà câu trả về

*Ai gọi: [`Interpreter`](#interpreter-tạo), [`Interpreter.verify`](#interpreterverify).*

```java 74
static QueryPipeline of(
        QueryContext context, OperationRecorder operations, Clause.Statement statement, Predicate<Row> results) {
    LimitedGraphSession data = context.data();
    return new QueryPipeline(
            context,
            operations,
            new ResultSender(results, statement.distinct(), context.memory()),
            statement.distinct() ? Long.MAX_VALUE : data.results() + 1L,
            data.helped() && !context.writing() && statement.mode() == Clause.Mode.RUN);
}
```

- **Dòng 81.** `data.results() + 1L`: Dư một dòng để biết là còn nữa.
- **Dòng 82.** Chỉ câu đọc, chạy thường, mới chia cho nhiều luồng. Câu ghi thì mọi thứ phải ở một luồng, còn `PROFILE` thì cần số đo rõ ràng.

### `QueryPipeline.nested`

Cho câu nằm trong `CALL { … }`: dùng chung mọi thứ với câu bên ngoài, chỉ khác nơi nhận kết quả.

*Ai gọi: [`NestedQuery`](#nestedquery-tạo).*

```java 86
static QueryPipeline nested(
        QueryContext context, OperationRecorder operations, Clause.Statement statement, Predicate<Row> results) {
    ResultSender sender = new ResultSender(results, statement.distinct(), context.memory());
    return new QueryPipeline(context, operations, sender, Long.MAX_VALUE, false);
}
```

### `QueryPipeline.forHelper`

Cho một luồng giúp việc làm một đoạn của câu. Mệnh đề cuối của đoạn chỉ được làm phần mà mỗi luồng tự làm được, còn lại để luồng chính làm khi ghép.

- `last`: nhận các dòng của mệnh đề cuối, khi nó không có hàm gộp

*Ai gọi: [`ParallelSegment.Helper`](#parallelsegmenthelper-tạo).*

```java 98
QueryPipeline forHelper(
        LimitedGraphSession view,
        QueryMemory memory,
        List<Clause> segment,
        Map<String, VariableKind> scope,
        RowConsumer last) {
    QueryPipeline helper = new QueryPipeline(
            context.forHelper(view, memory),
            OperationRecorder.off(),
            new ResultSender(row -> false, false, memory),
            mostResults,
            false);
    Clause end = segment.getLast();
    helper.entries.put(end, helper.projections.connectForHelper(projection(end), last));
    helper.buildFrom(segment, 0, scope);
    return helper;
}
```

- **Dòng 105.** [`QueryContext.forHelper`](#querycontextforhelper): Cho một luồng giúp việc.
- **Dòng 111.** [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper): Phần của mệnh đề này mà mỗi luồng giúp việc tự làm được với các dòng của mình, còn lại để luồng chính làm khi ghép.
- **Dòng 112.** [`QueryPipeline.buildFrom`](#querypipelinebuildfrom): Dựng chuỗi nơi nhận cho các mệnh đề từ vị trí `at`.

### `QueryPipeline.build`

Dựng từng phần của câu, các phần được nối bằng UNION.

- `scopes`: mỗi phần thấy những biến nào

*Ai gọi: [`Interpreter.build`](#interpreterbuild), [`NestedQuery`](#nestedquery-tạo).*

```java 123
List<RowConsumer> build(Clause.Statement statement, List<Map<String, VariableKind>> scopes) {
    List<RowConsumer> parts = new ArrayList<>();
    for (int i = 0; i < scopes.size(); i++) {
        List<Clause> part = statement.parts().get(i);
        Map<String, VariableKind> scope = scopes.get(i);
        PlanOperation union = scopes.size() > 1 ? operations.add(Kind.UNION, null, null) : null;
        parts.add(operations.within(union, () -> buildFrom(part, 0, scope)));
    }
    check(
            parts.size() == 1 || partsReturnSameColumns(parts.size()),
            "Các phần nối bằng UNION phải RETURN cùng tên cột và cùng thứ tự");
    return parts;
}
```

- **Dòng 129.** [`OperationRecorder.within`](#operationrecorderwithin): Dựng một phần mà các bước của nó nằm bên trong `operation`.
- **Dòng 131.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `QueryPipeline.partsReturnSameColumns`

*Ai gọi: [`QueryPipeline.build`](#querypipelinebuild).*

```java 137
private boolean partsReturnSameColumns(int parts) {
    return returned.size() == parts
            && returned.stream()
                            .map(columns -> List.copyOf(columns.keySet()))
                            .distinct()
                            .count()
                    == 1;
}
```

- **Dòng 142.** `count` của `Stream`: đếm.

### `QueryPipeline.buildFrom`

Dựng chuỗi nơi nhận cho các mệnh đề từ vị trí `at`. `scope` là những biến đang có ở đó.

Hàm trung tâm. Đệ quy: dựng mệnh đề `at`, trong đó phần sau được dựng bằng cách gọi lại với `at + 1`.

*Ai gọi: [`QueryPipeline.forHelper`](#querypipelineforhelper), [`QueryPipeline.build`](#querypipelinebuild).*

```java 147
private RowConsumer buildFrom(List<Clause> clauses, int at, Map<String, VariableKind> scope) {
    if (at == clauses.size()) {
        return row -> true;
    }
    Clause clause = clauses.get(at);
    // Chỉ có sẵn khi dựng cho luồng giúp việc: mệnh đề cuối của đoạn.
    RowConsumer ready = entries.get(clause);
    if (ready != null) {
        return ready;
    }
    RowConsumer entry = buildClause(clause, scope, after -> buildFrom(clauses, at + 1, after));
    if (context.writing()) {
        return entry instanceof AllRows ? entry : new AllRows(context.memory(), rows -> {}, entry);
    }
    entries.put(clause, entry);
    List<Clause> segment = parallel ? ParallelSegment.startingAt(clauses, at) : List.of();
    return segment.isEmpty() ? entry : new ParallelSegment(this, segment, scope, at == 0);
}
```

- **Dòng 148.** `if (at == clauses.size()) {`: Hết câu ghi mà không có `RETURN`: nhận dòng và bỏ đi.
- **Dòng 162.** [`ParallelSegment.startingAt`](#parallelsegmentstartingat): Đoạn bắt đầu từ mệnh đề thứ `at`.
- **Dòng 163.** Đoạn chia được cho nhiều luồng thì bọc bằng [`ParallelSegment`](#parallelsegmentjava).

### `QueryPipeline.buildClause`

*Ai gọi: [`QueryPipeline.buildFrom`](#querypipelinebuildfrom).*

```java 166
private RowConsumer buildClause(Clause clause, Map<String, VariableKind> scope, NextClause next) {
    return switch (clause) {
        case Clause.Match match -> readClauses.buildMatch(match, scope, next);
        case Clause.Unwind unwind -> readClauses.buildUnwind(unwind, scope, next);
        case Clause.Listing listing -> readClauses.buildListing(listing, scope, next);
        case Clause.Create create -> writeClauses.buildCreate(create, scope, next);
        case Clause.Merge merge -> writeClauses.buildMerge(merge, scope, next);
        case Clause.Set set -> writeClauses.buildSet(set, scope, next);
        case Clause.Delete delete -> writeClauses.buildDelete(delete, scope, next);
        case Clause.Project project -> buildProjection(project, scope, next);
        case Clause.Nested nested -> buildNested(nested, scope, next);
    };
}
```

- **Dòng 174.** [`WriteClauseBuilder.buildDelete`](#writeclausebuilderbuilddelete): Phải đủ mọi dòng mới xóa: xóa sớm một đỉnh thì những dòng sau không còn đọc được nó.

### `QueryPipeline.buildProjection`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 180
private RowConsumer buildProjection(Clause.Project project, Map<String, VariableKind> scope, NextClause next) {
    ProjectionBuilder.Stage stage = projections.build(project, scope, next);
    tails.put(project, stage.tail());
    if (project.returning()) {
        returned.add(stage.columns());
    }
    return stage.entry();
}
```

### `QueryPipeline.buildNested`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 189
private RowConsumer buildNested(Clause.Nested nested, Map<String, VariableKind> scope, NextClause next) {
    PlanOperation operation = operations.add(Kind.CALL, null, operations.expected());
    NestedQuery query = new NestedQuery(nested, scope, context, operations.inside(operation));
    return operations.connect(operation, next.after(query.after()), query::connectTo);
}
```

- **Dòng 190.** [`OperationRecorder.expected`](#operationrecorderexpected): Tới đây có khoảng bao nhiêu dòng.
- **Dòng 191.** [`OperationRecorder.inside`](#operationrecorderinside): Để ghi các bước của câu con vào bên trong bước này.
- **Dòng 192.** [`OperationRecorder.connect`](#operationrecorderconnect): Nối một bước vào trước `next`. [`NestedQuery.after`](#nestedqueryafter): Những biến có được sau khi chạy xong câu bên trong. [`NestedQuery.connectTo`](#nestedqueryconnectto): Nối mệnh đề sau vào.

### `QueryPipeline.context`

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren), [`BranchRunner.itemsOf`](#branchrunneritemsof), [`BranchRunner.splitter`](#branchrunnersplitter).*

```java 197
QueryContext context() {
    return context;
}
```

### `QueryPipeline.returned`

*Ai gọi: [`Interpreter.run`](#interpreterrun-2), [`NestedQuery`](#nestedquery-tạo).*

```java 201
List<Map<String, VariableKind>> returned() {
    return returned;
}
```

### `QueryPipeline.plan`

*Ai gọi: [`BranchRunner.Siblings.takeRemaining`](#branchrunnersiblingstakeremaining), [`BranchRunner.isDivisible`](#branchrunnerisdivisible), [`BranchRunner.children`](#branchrunnerchildren), [`BranchRunner.isOnLastEdge`](#branchrunnerisonlastedge), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges), [`BranchRunner.finish`](#branchrunnerfinish).*

```java 205
MatchPlan plan(Clause clause) {
    return context.plans().get(clause);
}
```

### `QueryPipeline.projection`

*Ai gọi: [`BranchRunner.children`](#branchrunnerchildren), [`ParallelSegment`](#parallelsegment-tạo), [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 209
Projection projection(Clause clause) {
    return context.projections().get(clause);
}
```

### `QueryPipeline.entry`

Chỗ nhận những dòng đi vào mệnh đề này.

*Ai gọi: [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges), [`BranchRunner.finish`](#branchrunnerfinish), [`ParallelSegment`](#parallelsegment-tạo), [`ParallelSegment.Helper`](#parallelsegmenthelper-tạo).*

```java 214
RowConsumer entry(Clause clause) {
    return entries.get(clause);
}
```

### `QueryPipeline.tail`

Chỗ nhận những dòng đã tính xong các cột của mệnh đề này, hoặc chính `Aggregation` nếu nó có hàm gộp.

*Ai gọi: [`ParallelSegment`](#parallelsegment-tạo).*

```java 219
RowConsumer tail(Clause clause) {
    return tails.get(clause);
}
```

### `QueryPipeline.forgetSentRows`

Để chạy lại câu nằm trong `CALL { … }` cho dòng sau.

*Ai gọi: [`NestedQuery.row`](#nestedqueryrow).*

```java 224
void forgetSentRows() {
    resultSender.clear();
}
```

- **Dòng 225.** [`ResultSender.clear`](#resultsenderclear): Quên những dòng đã đưa, để chạy lại từ đầu.

### `QueryPipeline.hire`

Mỗi lúc chỉ có một tổ. Trả về null nếu đang có tổ khác làm.

*Ai gọi: [`ParallelSegment.share`](#parallelsegmentshare), [`ParallelSegment.end`](#parallelsegmentend).*

```java 231
<T, R> ParallelExecutor<T, R> hire(
        Function<LimitedGraphSession, ParallelExecutor.Worker<T, R>> worker, ParallelExecutor.Lead<T, R> lead) {
    if (parallelExecutor != null) {
        return null;
    }
    ParallelExecutor<T, R> hired = context.data().crew(worker, lead);
    parallelExecutor = hired;
    return hired;
}
```

- **Dòng 233.** `if (parallelExecutor != null) {`: Mỗi câu chỉ một tổ ở một thời điểm.
- **Dòng 236.** [`LimitedGraphSession.crew`](../execution/hop-dong.md#limitedgraphsessioncrew): Lập một tổ luồng để làm nhanh hơn.

### `QueryPipeline.dismiss`

*Ai gọi: [`Interpreter.execute`](#interpreterexecute), [`ParallelSegment.end`](#parallelsegmentend).*

```java 241
void dismiss() {
    if (parallelExecutor != null) {
        parallelExecutor.close();
    }
    parallelExecutor = null;
}
```

- **Dòng 243.** [`ParallelExecutor.close`](../execution/hop-dong.md#parallelexecutorclose): Cho mọi luồng giúp việc nghỉ và chờ tới khi luồng cuối cùng rời đi, vì ngay sau đó dữ liệu có thể bị đóng.

## `ReadClauseBuilder.java`

*Lớp, 116 dòng, `query/cypher/run/ReadClauseBuilder.java`.*

Dựng những mệnh đề chỉ đọc: MATCH, UNWIND và các lệnh `CALL db.…` liệt kê tên.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`VariableKind`](cu-phap.md#variablekindjava), [`EachRow`](#eachrowjava), [`RowConsumer`](#rowconsumerjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`Clause`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`ExprText`](cu-phap.md#exprtextjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 22
final class ReadClauseBuilder {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ClausePlanner planner;
    private final SemanticChecker checker;
```

- **Dòng 23.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 24.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.
- **Dòng 25.** `planner`: [`ClausePlanner`](#clauseplannerjava). Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần.
- **Dòng 26.** `checker`: [`SemanticChecker`](cu-phap.md#semanticcheckerjava). Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ.

### `ReadClauseBuilder (tạo)`

*Ai gọi: [`QueryPipeline`](#querypipeline-tạo).*

```java 28
ReadClauseBuilder(QueryContext context, OperationRecorder operations, ClausePlanner planner) {
    this.context = context;
    this.operations = operations;
    this.planner = planner;
    this.checker = context.checker();
}
```

### `ReadClauseBuilder.buildMatch`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 35
RowConsumer buildMatch(Clause.Match match, Map<String, VariableKind> scope, NextClause next) {
    Map<String, VariableKind> after = checker.bind(match.patterns(), scope);
    if (match.where() != null) {
        checker.verify(match.where(), after);
    }
    MatchPlan plan = planner.plan(match, match.patterns(), match.where(), scope);
    if (!match.optional()) {
        return new EachRow(
                context.memory(), (row, out) -> context.matcher().match(plan, row, out::row), next.after(after));
    }
    List<String> added =
            after.keySet().stream().filter(name -> !scope.containsKey(name)).toList();
    return new EachRow(context.memory(), (row, out) -> matchOptional(plan, added, row, out), next.after(after));
}
```

- **Dòng 36.** [`SemanticChecker.bind`](cu-phap.md#semanticcheckerbind): Kiểm tra các mẫu cần tìm, và trả về mọi biến có được sau khi tìm thấy.
- **Dòng 38.** [`SemanticChecker.verify`](cu-phap.md#semanticcheckerverify): Kiểm tra một biểu thức không được chứa hàm gộp.
- **Dòng 43.** [`PatternMatcher.match`](tim-mau.md#patternmatchermatch): Đưa cho `found` từng dòng tìm được. [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.
- **Dòng 47.** [`ReadClauseBuilder.matchOptional`](#readclausebuildermatchoptional): Không tìm thấy gì thì vẫn đưa ra một dòng, với mọi biến mới là null.

### `ReadClauseBuilder.matchOptional`

Không tìm thấy gì thì vẫn đưa ra một dòng, với mọi biến mới là null.

*Ai gọi: [`ReadClauseBuilder.buildMatch`](#readclausebuilderbuildmatch).*

```java 51
private boolean matchOptional(MatchPlan plan, List<String> added, Row row, RowConsumer out) {
    boolean[] found = {false};
    boolean more = context.matcher().match(plan, row, result -> {
        found[0] = true;
        return out.row(result);
    });
    if (found[0]) {
        return more;
    }
    Row empty = row;
    for (String name : added) {
        empty = empty.with(name, null);
    }
    return out.row(empty);
}
```

### `ReadClauseBuilder.buildUnwind`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 67
RowConsumer buildUnwind(Clause.Unwind unwind, Map<String, VariableKind> scope, NextClause next) {
    checker.verify(unwind.list(), scope);
    Map<String, VariableKind> after = withNewVariable(scope, unwind.variable());
    PlanOperation operation =
            operations.add(Kind.UNWIND, ExprText.of(unwind.list()) + " AS " + unwind.variable(), null);
    return operations.connect(
            operation,
            next.after(after),
            to -> new EachRow(context.memory(), (row, out) -> unwind(unwind, row, out), to));
}
```

- **Dòng 72.** [`OperationRecorder.connect`](#operationrecorderconnect): Nối một bước vào trước `next`.

### `ReadClauseBuilder.unwind`

`UNWIND [1,2,3] AS x` biến một dòng thành ba dòng.

*Ai gọi: [`ReadClauseBuilder.buildUnwind`](#readclausebuilderbuildunwind).*

```java 78
private boolean unwind(Clause.Unwind unwind, Row row, RowConsumer out) {
    for (Object item : CypherValues.list(context.evaluator().value(unwind.list(), row))) {
        context.data().budget().step();
        if (!out.row(row.with(unwind.variable(), item))) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 79.** [`CypherValues.list`](gia-tri.md#cyphervalueslist): Giá trị này phải là danh sách.
- **Dòng 80.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.

### `ReadClauseBuilder.buildListing`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 88
RowConsumer buildListing(Clause.Listing listing, Map<String, VariableKind> scope, NextClause next) {
    Map<String, VariableKind> after = withNewVariable(scope, listing.variable());
    if (listing.where() != null) {
        checker.verify(listing.where(), after);
    }
    return operations.connect(
            operations.add(Kind.PROCEDURE, listing.variable(), null),
            next.after(after),
            to -> new EachRow(context.memory(), (row, out) -> listNames(listing, row, out), to));
}
```

### `ReadClauseBuilder.listNames`

*Ai gọi: [`ReadClauseBuilder.buildListing`](#readclausebuilderbuildlisting).*

```java 99
private boolean listNames(Clause.Listing listing, Row row, RowConsumer out) {
    Expr where = listing.where();
    for (String name : listing.procedure().names(context.data().schema())) {
        Row found = row.with(listing.variable(), name);
        if ((where == null || context.evaluator().test(where, found)) && !out.row(found)) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 103.** [`Evaluator.test`](gia-tri.md#evaluatortest): Điều kiện có đúng không.

### `ReadClauseBuilder.withNewVariable`

*Ai gọi: [`ReadClauseBuilder.buildUnwind`](#readclausebuilderbuildunwind), [`ReadClauseBuilder.buildListing`](#readclausebuilderbuildlisting).*

```java 110
private static Map<String, VariableKind> withNewVariable(Map<String, VariableKind> scope, String variable) {
    check(!scope.containsKey(variable), "Đã có biến '%s'", variable);
    Map<String, VariableKind> after = new LinkedHashMap<>(scope);
    after.put(variable, VariableKind.VALUE);
    return after;
}
```

- **Dòng 111.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

## `WriteClauseBuilder.java`

*Lớp, 145 dòng, `query/cypher/run/WriteClauseBuilder.java`.*

Dựng những mệnh đề ghi: CREATE, MERGE, SET, DELETE. Việc ghi thật nằm ở `WriteClauses`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`VariableKind`](cu-phap.md#variablekindjava), [`AllRows`](#allrowsjava), [`EachRow`](#eachrowjava), [`RowConsumer`](#rowconsumerjava), [`MatchPlan`](ke-hoach.md#matchplanjava), [`PlanOperation`](ke-hoach.md#planoperationjava), [`PlanOperation.Kind`](ke-hoach.md#planoperationjava), [`Clause`](cu-phap.md#clausejava), [`ExprText`](cu-phap.md#exprtextjava), [`Pattern`](cu-phap.md#patternjava), [`Row`](gia-tri.md#rowjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 22
final class WriteClauseBuilder {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final ClausePlanner planner;
    private final SemanticChecker checker;
    private final WriteClauses writeClauses;
```

- **Dòng 23.** `context`: [`QueryContext`](#querycontextjava). Đồ nghề chung của một câu đang chạy.
- **Dòng 24.** `operations`: [`OperationRecorder`](#operationrecorderjava). Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE.
- **Dòng 25.** `planner`: [`ClausePlanner`](#clauseplannerjava). Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần.
- **Dòng 26.** `checker`: [`SemanticChecker`](cu-phap.md#semanticcheckerjava). Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ.
- **Dòng 27.** `writeClauses`: [`WriteClauses`](#writeclausesjava). Các lệnh ghi: CREATE, SET, DELETE.

### `WriteClauseBuilder (tạo)`

*Ai gọi: [`QueryPipeline`](#querypipeline-tạo).*

```java 29
WriteClauseBuilder(QueryContext context, OperationRecorder operations, ClausePlanner planner) {
    this.context = context;
    this.operations = operations;
    this.planner = planner;
    this.checker = context.checker();
    this.writeClauses = context.writeClauses();
}
```

### `WriteClauseBuilder.buildCreate`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 37
RowConsumer buildCreate(Clause.Create create, Map<String, VariableKind> scope, NextClause next) {
    Map<String, VariableKind> after = checker.create(create.patterns(), scope, false);
    PlanOperation operation = operations.add(Kind.CREATE, textOf(create.patterns()), operations.expected());
    return operations.connect(
            operation,
            next.after(after),
            to -> new EachRow(context.memory(), (row, out) -> out.row(createAll(create.patterns(), row)), to));
}
```

- **Dòng 38.** [`SemanticChecker.create`](cu-phap.md#semanticcheckercreate): Như `bind`, với các mẫu trong CREATE và MERGE: phải đủ thông tin để thêm được đỉnh và cạnh.
- **Dòng 39.** [`OperationRecorder.expected`](#operationrecorderexpected): Tới đây có khoảng bao nhiêu dòng.
- **Dòng 40.** [`OperationRecorder.connect`](#operationrecorderconnect): Nối một bước vào trước `next`.
- **Dòng 43.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.

### `WriteClauseBuilder.createAll`

*Ai gọi: [`WriteClauseBuilder.buildCreate`](#writeclausebuilderbuildcreate).*

```java 46
private Row createAll(List<Pattern> patterns, Row row) {
    Row now = row;
    for (Pattern pattern : patterns) {
        now = writeClauses.create(pattern, now);
    }
    return now;
}
```

- **Dòng 49.** [`WriteClauses.create`](#writeclausescreate): Thêm mọi đỉnh và cạnh trong mẫu mà dòng này chưa có.

### `WriteClauseBuilder.buildSet`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 54
RowConsumer buildSet(Clause.Set set, Map<String, VariableKind> scope, NextClause next) {
    verify(set.items(), scope);
    String detail = set.items().stream().map(WriteClauseBuilder::targetOf).collect(Collectors.joining(", "));
    return operations.connect(
            operations.add(Kind.SET, detail, operations.expected()),
            next.after(scope),
            to -> new EachRow(
                    context.memory(),
                    (row, out) -> {
                        writeClauses.assign(set.items(), row);
                        return out.row(row);
                    },
                    to));
}
```

- **Dòng 63.** [`WriteClauses.assign`](#writeclausesassign): SET: sửa thuộc tính theo từng phép gán, lần lượt.

### `WriteClauseBuilder.targetOf`

*Ai gọi: [`WriteClauseBuilder.buildSet`](#writeclausebuilderbuildset).*

```java 69
private static String targetOf(Clause.Assignment item) {
    String target = ExprText.of(item.target());
    return item.key() == null ? target : target + "." + item.key();
}
```

### `WriteClauseBuilder.buildDelete`

Phải đủ mọi dòng mới xóa: xóa sớm một đỉnh thì những dòng sau không còn đọc được nó.

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 75
RowConsumer buildDelete(Clause.Delete delete, Map<String, VariableKind> scope, NextClause next) {
    delete.elements().forEach(element -> checker.verify(element, scope));
    String detail = delete.elements().stream().map(ExprText::of).collect(Collectors.joining(", "));
    return operations.connect(
            operations.add(Kind.DELETE, detail, operations.expected()),
            next.after(scope),
            to -> new AllRows(context.memory(), rows -> writeClauses.delete(delete, rows), to));
}
```

- **Dòng 76.** [`SemanticChecker.verify`](cu-phap.md#semanticcheckerverify): Kiểm tra một biểu thức không được chứa hàm gộp.
- **Dòng 81.** [`WriteClauses.delete`](#writeclausesdelete): Xóa cho mọi dòng cùng lúc: cạnh trước, đỉnh sau, nên câu viết theo thứ tự nào cũng được.

### `WriteClauseBuilder.buildMerge`

*Ai gọi: [`QueryPipeline.buildClause`](#querypipelinebuildclause).*

```java 84
RowConsumer buildMerge(Clause.Merge merge, Map<String, VariableKind> scope, NextClause next) {
    List<Pattern> patterns = List.of(merge.pattern());
    Map<String, VariableKind> after = checker.create(patterns, scope, true);
    verify(merge.onCreate(), after);
    verify(merge.onMatch(), after);
    Double before = operations.expected();
    MatchPlan plan = planner.plan(merge, patterns, null, scope);
    boolean single = after.size() - scope.size() == 1;
    return operations.connect(
            operations.add(Kind.MERGE, textOf(patterns), before),
            next.after(after),
            to -> new EachRow(context.memory(), (row, out) -> merge(merge, plan, single, row, out), to));
}
```

- **Dòng 95.** [`WriteClauseBuilder.merge`](#writeclausebuildermerge): Tìm trước, không thấy mới thêm.

### `WriteClauseBuilder.merge`

Tìm trước, không thấy mới thêm.

"Tìm, chưa có thì thêm".

- `single`: mẫu chỉ thêm đúng một đỉnh hoặc một cạnh

*Ai gọi: [`WriteClauseBuilder.buildMerge`](#writeclausebuilderbuildmerge).*

```java 103
private boolean merge(Clause.Merge merge, MatchPlan plan, boolean single, Row row, RowConsumer out) {
    List<Row> found = find(plan, row);
    List<Clause.Assignment> changes = merge.onMatch();
    if (found.isEmpty()) {
        try {
            found.add(writeClauses.create(merge.pattern(), row));
            changes = merge.onCreate();
        } catch (DomainException e) {
            // Giao dịch khác có thể vừa thêm đúng thứ này, nên tìm lại. Chỉ làm được khi lần thêm hỏng chưa để lại
            // gì.
            found = single ? find(plan, row) : List.of();
            if (found.isEmpty()) {
                throw e;
            }
        }
    }
    for (Row result : found) {
        writeClauses.assign(changes, result);
        out.row(result);
    }
    return true;
}
```

- **Dòng 110.** `} catch (DomainException e) {`: Hai người cùng `MERGE` một đỉnh: người sau thêm bị báo trùng. Tìm lại thì thấy đỉnh của người trước, đúng ý câu lệnh.

### `WriteClauseBuilder.find`

*Ai gọi: [`WriteClauseBuilder.merge`](#writeclausebuildermerge).*

```java 126
private List<Row> find(MatchPlan plan, Row row) {
    List<Row> found = new ArrayList<>();
    context.matcher().match(plan, row, found::add);
    return found;
}
```

- **Dòng 128.** `context.matcher().match(plan, row, found::add);`: Bước một: tìm.

### `WriteClauseBuilder.verify`

*Ai gọi: [`WriteClauseBuilder.buildSet`](#writeclausebuilderbuildset), [`WriteClauseBuilder.buildMerge`](#writeclausebuilderbuildmerge).*

```java 132
private void verify(List<Clause.Assignment> items, Map<String, VariableKind> scope) {
    for (Clause.Assignment item : items) {
        checker.verify(item.target(), scope);
        if (item.key() != null) {
            checker.property(item.key());
        }
        checker.verify(item.value(), scope);
    }
}
```

### `WriteClauseBuilder.textOf`

*Ai gọi: [`WriteClauseBuilder.buildCreate`](#writeclausebuilderbuildcreate), [`WriteClauseBuilder.buildMerge`](#writeclausebuilderbuildmerge).*

```java 142
private static String textOf(List<Pattern> patterns) {
    return patterns.stream().map(ExprText::of).collect(Collectors.joining(", "));
}
```

## `WriteClauses.java`

*Lớp, 201 dòng, `query/cypher/run/WriteClauses.java`.*

Các lệnh ghi: CREATE, SET, DELETE. Đếm luôn số thay đổi để trả lời cho câu không có RETURN.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`IfExists`](../graphdata/kieu.md#ifexistsjava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`Evaluator`](gia-tri.md#evaluatorjava), [`PathBinder`](tim-mau.md#pathbinderjava), [`Clause`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`Pattern`](cu-phap.md#patternjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`Node`](gia-tri.md#nodejava), [`Relationship`](gia-tri.md#relationshipjava), [`Row`](gia-tri.md#rowjava), [`Path`](hop-dong.md#pathjava).

### Khai báo

```java 32
final class WriteClauses {
    static final List<String> COUNTS = List.of("Đỉnh thêm", "Cạnh thêm", "Thuộc tính đổi", "Đỉnh xóa", "Cạnh xóa");

    private final LimitedGraphSession data;
    private final Evaluator evaluator;
    private long verticesAdded;
    private long edgesAdded;
    private long propertiesSet;
    private long verticesRemoved;
    private long edgesRemoved;

    WriteClauses(LimitedGraphSession data, Evaluator evaluator) {
        this.data = data;
        this.evaluator = evaluator;
    }
```

- **Dòng 33.** `static final List<String> COUNTS`: Tên cột khi câu ghi không có `RETURN`.
- **Dòng 35.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 36.** `evaluator`: [`Evaluator`](gia-tri.md#evaluatorjava). Tính giá trị của biểu thức trên một dòng.

### `WriteClauses.counts`

*Ai gọi: [`Interpreter.run`](#interpreterrun-2).*

```java 48
List<Object> counts() {
    return List.of(verticesAdded, edgesAdded, propertiesSet, verticesRemoved, edgesRemoved);
}
```

### `WriteClauses.create`

Thêm mọi đỉnh và cạnh trong mẫu mà dòng này chưa có.

Đi hai lượt: đỉnh trước, cạnh sau, vì cạnh cần ID của hai đầu.

*Ai gọi: [`WriteClauseBuilder.createAll`](#writeclausebuildercreateall), [`WriteClauseBuilder.merge`](#writeclausebuildermerge).*

```java 53
Row create(Pattern pattern, Row row) {
    Row now = row;
    for (Pattern.Node node : pattern.nodes()) {
        if (!now.has(node.variable())) {
            now = now.with(node.variable(), addVertex(node, now));
        }
    }
    for (int i = 0; i < pattern.edges().size(); i++) {
        Pattern.Edge edge = pattern.edges().get(i);
        Node left = Node.require(now.get(pattern.nodes().get(i).variable()));
        Node right = Node.require(now.get(pattern.nodes().get(i + 1).variable()));
        boolean forward = edge.direction() != Direction.IN;
        now = now.with(
                edge.variable(), forward ? addEdge(edge, left, right, now) : addEdge(edge, right, left, now));
    }
    return pattern.variable() == null ? now : PathBinder.bindPath(pattern, now);
}
```

- **Dòng 56.** `if (!now.has(node.variable())) {`: `MATCH (a) CREATE (a)-[:quen]->(b)`: `a` có rồi, chỉ thêm `b`.
- **Dòng 62.** [`Node.require`](gia-tri.md#noderequire): Giá trị này phải là một đỉnh, không thì câu viết sai.
- **Dòng 68.** [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath): `p = (a)-[r]->(b)`: dòng đã có a, r, b thì thêm p.

### `WriteClauses.addVertex`

*Ai gọi: [`WriteClauses.create`](#writeclausescreate).*

```java 71
private Node addVertex(Pattern.Node node, Row row) {
    Map<String, Object> properties = values(node.properties(), row);
    Object id = null;
    for (String key : List.copyOf(properties.keySet())) {
        if (SemanticChecker.isId(data.schema(), key)) {
            id = properties.remove(key);
        }
    }
    Vertex vertex = data.editor().addVertex(node.labels().getFirst(), id, properties, IfExists.FAIL);
    verticesAdded++;
    return new Node(vertex);
}
```

- **Dòng 72.** [`WriteClauses.values`](#writeclausesvalues): Thuộc tính null nghĩa là không có thuộc tính đó.
- **Dòng 75.** [`SemanticChecker.isId`](cu-phap.md#semanticcheckerisid): Tên này chỉ ID chứ không phải một thuộc tính: `~id` thì luôn vậy, còn `id` thì khi schema không có thuộc tính tên id.
- **Dòng 79.** [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor): Để ghi.

### `WriteClauses.addEdge`

*Ai gọi: [`WriteClauses.create`](#writeclausescreate).*

```java 84
private Relationship addEdge(Pattern.Edge edge, Node source, Node target, Row row) {
    Map<String, Object> properties = values(edge.properties(), row);
    Edge added =
            data.editor().addEdge(edge.labels().getFirst(), source.id(), target.id(), properties, IfExists.FAIL);
    edgesAdded++;
    return new Relationship(added);
}
```

### `WriteClauses.values`

Thuộc tính null nghĩa là không có thuộc tính đó.

*Ai gọi: [`WriteClauses.addVertex`](#writeclausesaddvertex), [`WriteClauses.addEdge`](#writeclausesaddedge).*

```java 93
private Map<String, Object> values(Map<String, Expr> properties, Row row) {
    Map<String, Object> values = evaluator.values(properties, row);
    values.values().removeIf(value -> value == null);
    return values;
}
```

- **Dòng 95.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.

### `WriteClauses.assign`

SET: sửa thuộc tính theo từng phép gán, lần lượt.

*Ai gọi: [`WriteClauseBuilder.buildSet`](#writeclausebuilderbuildset), [`WriteClauseBuilder.merge`](#writeclausebuildermerge).*

```java 100
void assign(List<Clause.Assignment> items, Row row) {
    for (Clause.Assignment item : items) {
        Object target = evaluator.value(item.target(), row);
        // Đỉnh từ OPTIONAL MATCH không tìm thấy thì bỏ qua.
        if (target != null) {
            hold(target);
            update(target, changesOf(item, target, evaluator.value(item.value(), row)));
        }
    }
}
```

- **Dòng 105.** [`WriteClauses.hold`](#writeclauseshold): Giữ khóa trước khi đọc thuộc tính cũ, để giao dịch khác không sửa xen vào giữa.
- **Dòng 106.** [`WriteClauses.changesOf`](#writeclauseschangesof): Những thuộc tính phải đổi.

### `WriteClauses.hold`

Giữ khóa trước khi đọc thuộc tính cũ, để giao dịch khác không sửa xen vào giữa.

*Ai gọi: [`WriteClauses.assign`](#writeclausesassign).*

```java 112
private void hold(Object target) {
    if (target instanceof Node node) {
        data.editor().holdVertex(node.id());
    }
    if (target instanceof Relationship relationship) {
        data.editor().holdEdge(relationship.id());
    }
}
```

- **Dòng 113.** `if (target instanceof Node node) {`: **Giữ chỗ trước, đọc sau.** `SET n.dem = n.dem + 1` do hai người chạy cùng lúc: không giữ trước thì cả hai cùng đọc 5 và cùng ghi 6. Lỗi này tên là *lost update*.
- **Dòng 114.** [`GraphWriteSession.holdVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Giữ đỉnh này cho tới hết giao dịch.
- **Dòng 117.** [`GraphWriteSession.holdEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Như `holdVertex`, với cạnh.

### `WriteClauses.changesOf`

Những thuộc tính phải đổi. Giá trị null nghĩa là bỏ thuộc tính đó.

*Ai gọi: [`WriteClauses.assign`](#writeclausesassign).*

```java 122
private Map<String, Object> changesOf(Clause.Assignment item, Object target, Object value) {
    Map<String, Object> changes = new HashMap<>();
    if (item.key() != null) {
        changes.put(item.key(), value);
        return changes;
    }
    if (item.replace()) {
        evaluator.properties(target).keySet().forEach(key -> changes.put(key, null));
    }
    changes.putAll(value == null ? Map.of() : evaluator.properties(value));
    // Kết quả thuật toán đang hiện kèm đỉnh không phải thuộc tính của nó. Câu tự viết tên đó ra thì vẫn báo lỗi.
    changes.keySet().removeIf(key -> AlgorithmResults.isResult(key) && !isWrittenIn(value, key));
    return changes;
}
```

- **Dòng 128.** `if (item.replace()) {`: `SET n = {…}` là thay hết, nên thuộc tính cũ được đánh dấu xóa trước.
- **Dòng 133.** [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.

### `WriteClauses.isWrittenIn`

*Ai gọi: [`WriteClauses.changesOf`](#writeclauseschangesof).*

```java 137
private static boolean isWrittenIn(Object value, String key) {
    return value instanceof Map<?, ?> written && written.containsKey(key);
}
```

### `WriteClauses.update`

*Ai gọi: [`WriteClauses.assign`](#writeclausesassign).*

```java 141
private void update(Object target, Map<String, Object> changes) {
    for (String key : changes.keySet()) {
        check(!SemanticChecker.isId(data.schema(), key), "Không sửa được ID");
    }
    switch (target) {
        case Node node -> data.editor().updateVertex(node.id(), changes);
        case Relationship relationship -> data.editor().updateEdge(relationship.id(), changes);
        default ->
            throw bad("Chỉ sửa được thuộc tính của đỉnh và cạnh, không sửa được %s", CypherValues.describe(target));
    }
    propertiesSet += changes.size();
}
```

- **Dòng 143.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 146.** [`GraphWriteSession.updateVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.
- **Dòng 147.** [`GraphWriteSession.updateEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó.
- **Dòng 149.** [`CypherValues.describe`](gia-tri.md#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.

### `WriteClauses.delete`

Xóa cho mọi dòng cùng lúc: cạnh trước, đỉnh sau, nên câu viết theo thứ tự nào cũng được.

*Ai gọi: [`WriteClauseBuilder.buildDelete`](#writeclausebuilderbuilddelete).*

```java 155
void delete(Clause.Delete clause, List<Row> rows) {
    Set<Relationship> links = new LinkedHashSet<>();
    Set<Node> nodes = new LinkedHashSet<>();
    for (Row row : rows) {
        for (Expr element : clause.elements()) {
            gather(evaluator.value(element, row), nodes, links);
        }
    }
    for (Relationship relationship : links) {
        if (data.editor().removeEdge(relationship.id())) {
            edgesRemoved++;
        }
    }
    for (Node node : nodes) {
        if (data.vertex(node.id()) != null) {
            removeVertex(node, clause.detach());
        }
    }
}
```

- **Dòng 164.** [`GraphWriteSession.removeEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Trả về false nếu không có cạnh này.
- **Dòng 169.** `if (data.vertex(node.id()) != null) {`: Đỉnh có thể đã bị xóa bởi lệnh trước trong cùng câu.

### `WriteClauses.removeVertex`

- `withEdges`: xóa cả cạnh của đỉnh; không thì đỉnh còn cạnh sẽ báo lỗi

*Ai gọi: [`WriteClauses.delete`](#writeclausesdelete).*

```java 176
private void removeVertex(Node node, boolean withEdges) {
    if (!withEdges && hasEdges(node)) {
        throw conflict("Đỉnh '%s' còn cạnh. Muốn xóa cả cạnh thì dùng DETACH DELETE", CypherValues.text(node));
    }
    edgesRemoved += data.removeVertex(node.id());
    verticesRemoved++;
}
```

- **Dòng 178.** Không để lại cạnh trỏ vào chỗ trống.
- **Dòng 180.** [`LimitedGraphSession.removeVertex`](../execution/hop-dong.md#limitedgraphsessionremovevertex): Xóa đỉnh cùng mọi cạnh của nó, trả về số cạnh.

### `WriteClauses.hasEdges`

*Ai gọi: [`WriteClauses.removeVertex`](#writeclausesremovevertex).*

```java 184
private boolean hasEdges(Node node) {
    try (Stream<Edge> edges = data.edges(node.id(), Direction.BOTH, List.of())) {
        return edges.iterator().hasNext();
    }
}
```

- **Dòng 185.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.

### `WriteClauses.gather`

Người dùng có thể xóa một đường đi hay một danh sách. Gỡ ra tới từng đỉnh, từng cạnh.
Gom mọi thứ cần xóa vào hai tập trước, rồi mới xóa. Nhờ vậy `DELETE a, r` viết theo thứ tự nào cũng được.

*Ai gọi: [`WriteClauses.delete`](#writeclausesdelete).*

```java 190
private static void gather(Object value, Set<Node> nodes, Set<Relationship> links) {
    switch (value) {
        case null -> {}
        case Node node -> nodes.add(node);
        case Relationship relationship -> links.add(relationship);
        case Path path -> path.steps().forEach(step -> gather(step, nodes, links));
        case List<?> items -> items.forEach(item -> gather(item, nodes, links));
        default ->
            throw bad("Chỉ xóa được đỉnh, cạnh và đường đi, không xóa được %s", CypherValues.describe(value));
    }
}
```

- **Dòng 195.** `case Path path -> path.steps().forEach(`: Xóa một đường đi là xóa từng đỉnh và cạnh trên đó.

## `AggregateTotal.java`

*Lớp, 130 dòng, `query/cypher/operator/AggregateTotal.java`.*

Kết quả đang cộng dồn của một hàm gộp trong một nhóm. Giá trị null bị bỏ qua.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava), [`Expr`](cu-phap.md#exprjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`ExactSum`](gia-tri.md#exactsumjava), [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 20
final class AggregateTotal {
    private final Expr.Call call;
    /** Khi có DISTINCT: các giá trị khác nhau đã gặp, tới lúc lấy kết quả mới tính. Null là không có DISTINCT. */
    private final Map<Object, Object> different;

    private final List<Object> items = new ArrayList<>();
    /** Chỉ sum và avg mới cần. */
    private final ExactSum sum;

    private long count;
    private Object best;
    /** Độ nặng của những giá trị đang giữ. */
    private long size;
```

- **Dòng 21.** `private final Expr.Call call;`: Một ô cộng dồn cho một lời gọi hàm gộp.
- **Dòng 25.** `items`: danh sách có thứ tự.

### `AggregateTotal (tạo)`

*Ai gọi: [`AggregateTotal.result`](#aggregatetotalresult), [`Aggregation.totals`](#aggregationtotals).*

```java 34
AggregateTotal(Expr.Call call) {
    this.call = call;
    this.different = call.distinct() ? new LinkedHashMap<>() : null;
    this.sum = Set.of("sum", "avg").contains(call.function()) ? new ExactSum() : null;
}
```

- **Dòng 37.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `AggregateTotal.size`

*Ai gọi: [`Aggregation.merge`](#aggregationmerge).*

```java 40
long size() {
    return size;
}
```

### `AggregateTotal.addFrom`

Tính đối số của hàm trên dòng này rồi cộng thêm vào. `count(*)` không có đối số thì chỉ đếm dòng.

*Ai gọi: [`Aggregation.row`](#aggregationrow).*

```java 45
void addFrom(Row row, ExpressionEvaluator evaluator, RetainedMemory retainedMemory) {
    if (call.arguments().isEmpty()) {
        count++;
        return;
    }
    Object item = evaluator.value(call.arguments().getFirst(), row);
    if (item != null && add(item)) {
        size += retainedMemory.value(item);
    }
}
```

- **Dòng 51.** [`AggregateTotal.add`](#aggregatetotaladd): Trả về true nếu phải giữ giá trị này lại.
- **Dòng 52.** [`RetainedMemory.value`](gia-tri.md#retainedmemoryvalue): Giữ thêm một giá trị.

### `AggregateTotal.add`

Trả về true nếu phải giữ giá trị này lại.

*Ai gọi: [`AggregateTotal.addFrom`](#aggregatetotaladdfrom), [`AggregateTotal.result`](#aggregatetotalresult).*

```java 57
private boolean add(Object item) {
    if (different != null) {
        return different.putIfAbsent(CypherValues.key(item), item) == null;
    }
    count++;
    switch (call.function()) {
        case "sum", "avg" -> sum.add(number(item));
        case "min", "max" -> best = better(item);
        case "collect" -> {
            return items.add(item);
        }
        default -> {}
    }
    return false;
}
```

- **Dòng 59.** [`CypherValues.key`](gia-tri.md#cyphervalueskey): Đổi giá trị thành khóa dùng được trong HashMap, sao cho hai giá trị coi là một thì khóa bằng nhau, ví dụ 1 và 1.0.
- **Dòng 64.** [`AggregateTotal.better`](#aggregatetotalbetter): Hai giá trị ngang nhau thì giữ cái gặp trước.

### `AggregateTotal.better`

Hai giá trị ngang nhau thì giữ cái gặp trước.

*Ai gọi: [`AggregateTotal.add`](#aggregatetotaladd), [`AggregateTotal.merge`](#aggregatetotalmerge).*

```java 74
private Object better(Object item) {
    if (best == null) {
        return item;
    }
    int sign = CypherValues.ORDER.compare(item, best);
    boolean better = call.function().equals("min") ? sign < 0 : sign > 0;
    return better ? item : best;
}
```

### `AggregateTotal.merge`

Ghép thêm phần đứng ngay sau. Trả về độ nặng phải giữ thêm.

*Ai gọi: [`Aggregation.merge`](#aggregationmerge).*

```java 84
long merge(AggregateTotal after) {
    long before = size;
    if (different != null) {
        after.different.forEach((key, item) -> {
            if (different.putIfAbsent(key, item) == null) {
                size += 1 + QueryMemory.size(item);
            }
        });
        return size - before;
    }
    count += after.count;
    if (after.best != null) {
        best = better(after.best);
    }
    if (sum != null) {
        sum.add(after.sum);
    }
    items.addAll(after.items);
    size += after.size;
    return size - before;
}
```

- **Dòng 89.** [`QueryMemory.size`](gia-tri.md#querymemorysize): Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong.

### `AggregateTotal.result`

*Ai gọi: [`Aggregation.end`](#aggregationend).*

```java 106
Object result() {
    if (different != null) {
        if (call.function().equals("count")) {
            return (long) different.size();
        }
        AggregateTotal all = new AggregateTotal(new Expr.Call(call.function(), false, call.arguments()));
        different.values().forEach(all::add);
        return all.result();
    }
    return switch (call.function()) {
        case "count" -> count;
        case "sum" -> sum.result();
        case "avg" -> count == 0 ? null : (Object) (sum.doubleValue() / count);
        case "collect" -> Collections.unmodifiableList(items);
        default -> best;
    };
}
```

- **Dòng 111.** `sum(DISTINCT x)`: đã có tập giá trị khác nhau, giờ cộng chúng như `sum` thường.
- **Dòng 117.** [`ExactSum.result`](gia-tri.md#exactsumresult): Chỉ cộng số nguyên thì ra số nguyên, có một số thực là ra số thực.

### `AggregateTotal.number`

*Ai gọi: [`AggregateTotal.add`](#aggregatetotaladd).*

```java 124
private Number number(Object item) {
    if (item instanceof Number number) {
        return number;
    }
    throw bad("Hàm %s() chỉ tính được số, không tính được %s", call.function(), CypherValues.describe(item));
}
```

- **Dòng 128.** [`CypherValues.describe`](gia-tri.md#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.

## `Aggregation.java`

*Lớp, 143 dòng, `query/cypher/operator/Aggregation.java`.*

WITH và RETURN có hàm gộp: các dòng giống nhau ở mọi cột không gộp thì vào chung một nhóm, mỗi nhóm cho ra một dòng.

Gộp nhóm. `RETURN a.tinh, count(*), avg(a.tuoi)`: cột `a.tinh` không gộp nên là **khóa**. Mỗi tỉnh một nhóm, mỗi nhóm hai ô cộng dồn.

Cypher không có `GROUP BY` như SQL, khóa được suy ra từ những cột không có hàm gộp.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AggregateCalls`](cu-phap.md#aggregatecallsjava), [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava), [`Clause`](cu-phap.md#clausejava), [`Expr`](cu-phap.md#exprjava), [`ExprVariables`](cu-phap.md#exprvariablesjava), [`Pattern`](cu-phap.md#patternjava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 23
public final class Aggregation implements RowConsumer {
```

- **Dòng 23.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 27.** `evaluator`: [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.
- **Dòng 28.** `queryMemory`: [`QueryMemory`](gia-tri.md#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 29.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.
- **Dòng 30.** `keys`: danh sách có thứ tự.
- **Dòng 35.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.

### `Aggregation.Group`

- `size`: độ nặng của `keys`

```java 25
public record Group(Row keys, long size, List<AggregateTotal> totals) {}
```

### `Aggregation (tạo)`

*Ai gọi: [`ProjectionBuilder.shape`](#projectionbuildershape).*

```java 38
public Aggregation(
        ExpressionEvaluator evaluator, QueryMemory queryMemory, List<Clause.Column> columns, RowConsumer next) {
    this.evaluator = evaluator;
    this.queryMemory = queryMemory;
    this.retainedMemory = new RetainedMemory(queryMemory);
    this.next = next;
    for (Clause.Column column : columns) {
        if (AggregateCalls.isIn(column.value())) {
            AggregateCalls.of(column.value())
                    .forEach(call -> calls.putIfAbsent(call, Pattern.hidden("gộp " + calls.size())));
        } else {
            keys.add(column);
        }
    }
    Map<Expr, String> names = new LinkedHashMap<>(calls);
    keys.forEach(key -> names.put(key.value(), key.name()));
    this.columns = columns.stream()
            .map(column -> new Clause.Column(column.name(), column.value().withNames(names)))
            .toList();
    for (Clause.Column column : this.columns) {
        ExprVariables.of(column.value()).stream()
                .filter(name -> !names.containsValue(name))
                .findFirst()
                .ifPresent(name -> {
                    throw bad(
                            "Cột '%s' trộn hàm gộp với '%s'. Hãy đưa phần không gộp thành một cột riêng",
                            column.name(), name);
                });
    }
}
```

- **Dòng 46.** [`AggregateCalls.of`](cu-phap.md#aggregatecallsof): Mọi lần gọi hàm gộp trong một biểu thức.
- **Dòng 47.** `sum(x) / count(x) + sum(x)`: `sum(x)` viết hai lần nhưng chỉ cộng một lần.
- **Dòng 55.** Biểu thức `sum(x) * 2` thành `biến_ẩn * 2`. Gộp xong, gán biến ẩn rồi tính như biểu thức thường.
- **Dòng 58.** [`ExprVariables.of`](cu-phap.md#exprvariablesof): Mọi tên biến mà biểu thức này lấy từ bên ngoài.
- **Dòng 60.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 61.** `ifPresent` của `Optional`: có thì làm, không có thì thôi.

### `Aggregation.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 19 chỗ khác.*

```java 69
@Override
public boolean row(Row row) {
    long mark = queryMemory.mark();
    Row values = Row.EMPTY;
    List<Object> key = new ArrayList<>();
    for (Clause.Column column : keys) {
        Object value = evaluator.value(column.value(), row);
        values = values.with(column.name(), value);
        key.add(CypherValues.key(value));
    }
    Group group = groups.get(key);
    if (group == null) {
        groups.put(key, group = new Group(values, retainedMemory.row(values), totals()));
    }
    for (AggregateTotal total : group.totals) {
        total.addFrom(row, evaluator, retainedMemory);
    }
    queryMemory.back(mark);
    return true;
}
```

- **Dòng 69.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 71.** [`QueryMemory.mark`](gia-tri.md#querymemorymark): Đánh dấu lúc này, để sau đó `back` bỏ hết những gì được tạo ra từ đây.
- **Dòng 77.** [`CypherValues.key`](gia-tri.md#cyphervalueskey): Đổi giá trị thành khóa dùng được trong HashMap, sao cho hai giá trị coi là một thì khóa bằng nhau, ví dụ 1 và 1.0.
- **Dòng 81.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.
- **Dòng 84.** [`AggregateTotal.addFrom`](#aggregatetotaladdfrom): Tính đối số của hàm trên dòng này rồi cộng thêm vào.

### `Aggregation.totals`

*Ai gọi: [`Aggregation.row`](#aggregationrow), [`Aggregation.end`](#aggregationend).*

```java 90
private List<AggregateTotal> totals() {
    return calls.keySet().stream()
            .map(call -> new AggregateTotal((Expr.Call) call))
            .toList();
}
```

### `Aggregation.release`

Lấy ra những nhóm đã gom được để giao cho luồng khác, còn mình thì trở về như lúc đầu.

*Ai gọi: [`Aggregation.end`](#aggregationend), [`ParallelSegment.Helper.handOver`](#parallelsegmenthelperhandover).*

```java 97
public Map<Object, Group> release() {
    Map<Object, Group> released = groups;
    groups = new LinkedHashMap<>();
    retainedMemory.handOver();
    return released;
}
```

- **Dòng 100.** [`RetainedMemory.handOver`](gia-tri.md#retainedmemoryhandover): Những thứ đang giữ đã giao cho bên khác, họ tự tính tiếp.

### `Aggregation.merge`

Ghép thêm những nhóm mà luồng khác gom từ các dòng đứng ngay sau những dòng đã có ở đây.

Ghép phần của luồng khác. Luôn ghép **theo thứ tự** dữ liệu, nên `collect` ra cùng một danh sách dù mấy luồng.

*Ai gọi: [`ParallelSegment.take`](#parallelsegmenttake).*

```java 105
public void merge(Map<Object, Group> more) {
    more.forEach((key, group) -> {
        Group mine = groups.putIfAbsent(key, group);
        if (mine == null) {
            retainedMemory.keep(group.size
                    + group.totals.stream().mapToLong(AggregateTotal::size).sum());
            return;
        }
        for (int i = 0; i < mine.totals.size(); i++) {
            retainedMemory.keep(mine.totals.get(i).merge(group.totals.get(i)));
        }
    });
}
```

- **Dòng 110.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.
- **Dòng 114.** [`AggregateTotal.merge`](#aggregatetotalmerge): Ghép thêm phần đứng ngay sau.

### `Aggregation.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 119
@Override
public void end() {
    // Không có dòng nào thì count(*) vẫn phải trả về 0.
    if (groups.isEmpty() && keys.isEmpty()) {
        groups.put(List.of(), new Group(Row.EMPTY, 0, totals()));
    }
    for (Group group : groups.values()) {
        Row values = group.keys;
        int at = 0;
        for (String name : calls.values()) {
            values = values.with(name, group.totals.get(at++).result());
        }
        Row result = Row.EMPTY;
        for (Clause.Column column : columns) {
            result = result.with(column.name(), evaluator.value(column.value(), values));
        }
        if (!next.row(result)) {
            break;
        }
    }
    retainedMemory.clear();
    release();
    next.end();
}
```

- **Dòng 122.** `if (groups.isEmpty() && keys.isEmpty())`: `MATCH (n:khong_co) RETURN count(n)` phải ra một dòng số 0, không phải bảng trống.
- **Dòng 135.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.
- **Dòng 139.** [`RetainedMemory.clear`](gia-tri.md#retainedmemoryclear): Không giữ gì nữa.
- **Dòng 140.** [`Aggregation.release`](#aggregationrelease): Lấy ra những nhóm đã gom được để giao cho luồng khác, còn mình thì trở về như lúc đầu.
- **Dòng 141.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `Aggregation.evaluator`

```java 27
private final ExpressionEvaluator evaluator;
```

### `Aggregation.queryMemory`

```java 28
private final QueryMemory queryMemory;
```

### `Aggregation.retainedMemory`

```java 29
private final RetainedMemory retainedMemory;
```

### `Aggregation.keys`

```java 30
private final List<Clause.Column> keys = new ArrayList<>();
```

### `Aggregation.calls`

```java 32
private final Map<Expr, String> calls = new LinkedHashMap<>();
```

### `Aggregation.columns`

```java 34
private final List<Clause.Column> columns;
```

### `Aggregation.next`

```java 35
private final RowConsumer next;
```

### `Aggregation.groups`

```java 36
private Map<Object, Group> groups = new LinkedHashMap<>();
```

- **Dòng 36.** `private Map<Object, Group> groups = new LinkedHashMap<>();`: Nhớ thứ tự gặp, nên kết quả ổn định giữa các lần chạy.

## `AllRows.java`

*Lớp, 41 dòng, `query/cypher/operator/AllRows.java`.*

Giữ lại cho tới khi đủ mọi dòng, làm một việc với tất cả, rồi mới đưa đi tiếp.

Ngược với [`EachRow`](#eachrowjava): giữ hết rồi mới làm. Tốn bộ nhớ, nên có [`RetainedMemory`](gia-tri.md#retainedmemoryjava) đếm.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).

**Dùng của dự án:** [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 11
public final class AllRows implements RowConsumer {
    private final Consumer<List<Row>> work;
    private final RowConsumer next;
    private final List<Row> rows = new ArrayList<>();
    private final RetainedMemory retainedMemory;
```

- **Dòng 11.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 12.** `work`: nhận một thứ, không trả gì.
- **Dòng 13.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.
- **Dòng 14.** `rows`: danh sách có thứ tự.
- **Dòng 15.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.

### `AllRows (tạo)`

*Ai gọi: [`QueryPipeline.buildFrom`](#querypipelinebuildfrom), [`WriteClauseBuilder.buildDelete`](#writeclausebuilderbuilddelete).*

```java 17
public AllRows(QueryMemory queryMemory, Consumer<List<Row>> work, RowConsumer next) {
    this.retainedMemory = new RetainedMemory(queryMemory);
    this.work = work;
    this.next = next;
}
```

### `AllRows.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 19 chỗ khác.*

```java 23
@Override
public boolean row(Row row) {
    retainedMemory.row(row);
    return rows.add(row);
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 25.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.

### `AllRows.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 29
@Override
public void end() {
    work.accept(rows);
    for (Row row : rows) {
        if (!next.row(row)) {
            break;
        }
    }
    retainedMemory.clear();
    rows.clear();
    next.end();
}
```

- **Dòng 33.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.
- **Dòng 37.** [`RetainedMemory.clear`](gia-tri.md#retainedmemoryclear): Không giữ gì nữa.
- **Dòng 39.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

## `DistinctRows.java`

*Lớp, 43 dòng, `query/cypher/operator/DistinctRows.java`.*

DISTINCT: dòng nào giống một dòng đã gặp ở mọi cột thì bỏ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 11
public final class DistinctRows implements RowConsumer {
    private final List<String> columns;
    private final RowConsumer next;
    private final Set<Object> seen = new HashSet<>();
    private final RetainedMemory retainedMemory;
```

- **Dòng 11.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 12.** `columns`: danh sách có thứ tự.
- **Dòng 13.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.
- **Dòng 14.** `seen`: tập hợp không trùng.
- **Dòng 15.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.

### `DistinctRows (tạo)`

*Ai gọi: [`ProjectionBuilder.connect`](#projectionbuilderconnect), [`ProjectionBuilder.connectForHelper`](#projectionbuilderconnectforhelper).*

```java 17
public DistinctRows(QueryMemory queryMemory, List<String> columns, RowConsumer next) {
    this.retainedMemory = new RetainedMemory(queryMemory);
    this.columns = columns;
    this.next = next;
}
```

### `DistinctRows.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges), [`BranchRunner.finish`](#branchrunnerfinish) và 18 chỗ khác.*

```java 23
@Override
public boolean row(Row row) {
    if (!seen.add(row.key(columns))) {
        return true;
    }
    retainedMemory.row(row);
    return next.row(row);
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 25.** [`Row.key`](gia-tri.md#rowkey): Khóa để biết hai dòng có cùng giá trị ở những biến này không.
- **Dòng 28.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.
- **Dòng 29.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.

### `DistinctRows.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 32
@Override
public void end() {
    clear();
    next.end();
}
```

- **Dòng 34.** [`DistinctRows.clear`](#distinctrowsclear): Quên những dòng đã gặp.
- **Dòng 35.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `DistinctRows.clear`

Quên những dòng đã gặp.

*Ai gọi: [`DistinctRows.end`](#distinctrowsend).*

```java 39
public void clear() {
    retainedMemory.clear();
    seen.clear();
}
```

- **Dòng 40.** [`RetainedMemory.clear`](gia-tri.md#retainedmemoryclear): Không giữ gì nữa.

## `EachRow.java`

*Lớp, 41 dòng, `query/cypher/operator/EachRow.java`.*

Xử lý từng dòng một, mỗi dòng cho ra không, một hoặc nhiều dòng.

Kiểu nơi nhận thường gặp nhất: một dòng vào, xử lý, đẩy ra ngay.

**Dùng của dự án:** [`QueryMemory`](gia-tri.md#querymemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 7
public final class EachRow implements RowConsumer {
```

- **Dòng 7.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 18.** `queryMemory`: [`QueryMemory`](gia-tri.md#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 20.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.

### `EachRow.Work`

Việc phải làm với một dòng.

```java 9
@FunctionalInterface
public interface Work {
    /**
     * @param next nơi nhận những dòng mà việc này đưa ra
     * @return false khi không cần thêm dòng nào nữa
     */
    boolean process(Row row, RowConsumer next);
}
```

- **Dòng 9.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 15.** `process`. Ai gọi: [`EachRow.row`](#eachrowrow).

### `EachRow.row`

Đi hết chuỗi nơi nhận rồi mới quay lại đây, nên những gì tạo ra cho dòng này đã dùng xong.

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 19 chỗ khác.*

```java 29
@Override
public boolean row(Row row) {
    long mark = queryMemory.mark();
    boolean more = work.process(row, next);
    queryMemory.back(mark);
    return more;
}
```

- **Dòng 29.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 31.** [`QueryMemory.mark`](gia-tri.md#querymemorymark): Đánh dấu lúc này, để sau đó `back` bỏ hết những gì được tạo ra từ đây.

### `EachRow.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 37
@Override
public void end() {
    next.end();
}
```

- **Dòng 39.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `EachRow.queryMemory`

```java 18
private final QueryMemory queryMemory;
```

### `EachRow.work`

```java 19
private final Work work;
```

### `EachRow.next`

```java 20
private final RowConsumer next;
```

### `EachRow.EachRow`

```java 22
public EachRow(QueryMemory queryMemory, Work work, RowConsumer next) {
    this.queryMemory = queryMemory;
    this.work = work;
    this.next = next;
}
```

## `ResultSender.java`

*Lớp, 47 dòng, `query/cypher/operator/ResultSender.java`.*

Đưa các dòng của RETURN cho bên hỏi. UNION không có ALL thì dòng nào đã đưa rồi sẽ không đưa lại.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).

**Dùng của dự án:** [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 12
public final class ResultSender {
    private final Predicate<Row> results;
    /** Các dòng đã đưa, null là được đưa trùng. */
    private final Set<Object> sent;

    private final RetainedMemory retainedMemory;
```

- **Dòng 13.** `results`: một vào, đúng/sai ra.
- **Dòng 17.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.

### `ResultSender (tạo)`

*Ai gọi: [`QueryPipeline.of`](#querypipelineof), [`QueryPipeline.nested`](#querypipelinenested), [`QueryPipeline.forHelper`](#querypipelineforhelper).*

```java 19
public ResultSender(Predicate<Row> results, boolean distinct, QueryMemory queryMemory) {
    this.results = results;
    this.sent = distinct ? new HashSet<>() : null;
    this.retainedMemory = new RetainedMemory(queryMemory);
}
```

### `ResultSender.send`

- `columns`: những cột mà câu trả về
- Trả về: false khi bên hỏi không cần thêm dòng nào nữa

*Ai gọi: [`ProjectionBuilder.build`](#projectionbuilderbuild).*

```java 29
public boolean send(List<String> columns, Row row) {
    if (sent == null) {
        return results.test(row);
    }
    if (!sent.add(row.key(columns))) {
        return true;
    }
    retainedMemory.row(row);
    return results.test(row);
}
```

- **Dòng 33.** [`Row.key`](gia-tri.md#rowkey): Khóa để biết hai dòng có cùng giá trị ở những biến này không.
- **Dòng 36.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.

### `ResultSender.clear`

Quên những dòng đã đưa, để chạy lại từ đầu.

*Ai gọi: [`QueryPipeline.forgetSentRows`](#querypipelineforgetsentrows).*

```java 41
public void clear() {
    if (sent != null) {
        retainedMemory.clear();
        sent.clear();
    }
}
```

- **Dòng 43.** [`RetainedMemory.clear`](gia-tri.md#retainedmemoryclear): Không giữ gì nữa.

## `RowConsumer.java`

*Interface, 12 dòng, `query/cypher/operator/RowConsumer.java`.*

Nơi nhận các dòng mà mệnh đề phía trước đưa ra. Mỗi mệnh đề là một nơi nhận, nối thành chuỗi.

Giao diện nhỏ nhất và quan trọng nhất của thư mục `run`. Mỗi mệnh đề là một `Rows`, nối thành ống:

```text
MATCH → WHERE → RETURN tính cột → ORDER BY → LIMIT → trả cho người dùng
```

Dòng được **đẩy** từ trái sang phải, từng dòng một. Câu trả về `false` đi ngược từ phải sang trái và nghĩa là "đủ rồi". Vì vậy `LIMIT 10` làm `MATCH` ngừng đọc kho.

Tên kỹ thuật: *push-based pipeline*. Neo4j bản mới và nhiều kho dữ liệu khác cũng chạy kiểu này.

**Dùng của dự án:** [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 6
public interface RowConsumer {
    /** Trả về false khi không cần thêm dòng nào nữa. */
    boolean row(Row row);
```

- **Dòng 8.** `row`. Người làm: [`Aggregation.row`](#aggregationrow), [`AllRows.row`](#allrowsrow), [`DistinctRows.row`](#distinctrowsrow), [`EachRow.row`](#eachrowrow), [`SkipLimit.row`](#skiplimitrow) và 5 lớp khác. Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 19 chỗ khác.

### `RowConsumer.end`

Báo là đã hết dòng. Sau đó nơi nhận phải trở về như lúc đầu, vì `CALL { … }` dùng lại nó cho lượt sau.

Có thân sẵn là `default` rỗng: nơi nhận nào không giữ gì thì khỏi viết hàm này. Nhờ vậy cũng viết được `Rows` bằng lambda.

*Người làm thật: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 4 lớp khác. Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Sorting.end`](#sortingend) và 7 chỗ khác.*

```java 11
default void end() {}
```

## `SkipLimit.java`

*Lớp, 38 dòng, `query/cypher/operator/SkipLimit.java`.*

SKIP và LIMIT: bỏ những dòng đầu, rồi chỉ đưa đi tiếp đủ số dòng cần.

**Dùng của dự án:** [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 6
public final class SkipLimit implements RowConsumer {
    private final long skip;
    private final long limit;
    private final RowConsumer next;
    private long skipped;
    private long sent;

    public SkipLimit(long skip, long limit, RowConsumer next) {
        this.skip = skip;
        this.limit = limit;
        this.next = next;
    }
```

- **Dòng 6.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 9.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.

### `SkipLimit.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges), [`BranchRunner.finish`](#branchrunnerfinish) và 18 chỗ khác.*

```java 19
@Override
public boolean row(Row row) {
    if (sent == limit) {
        return false;
    }
    if (skipped < skip) {
        skipped++;
        return true;
    }
    sent++;
    return next.row(row) && sent < limit;
}
```

- **Dòng 19.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 29.** `return next.row(row) && sent < limit;`: Vừa đủ là báo dừng ngay, không chờ dòng kế.

### `SkipLimit.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`Sorting.end`](#sortingend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 32
@Override
public void end() {
    skipped = 0;
    sent = 0;
    next.end();
}
```

- **Dòng 34.** `skipped = 0;`: Trở về như lúc đầu, vì `CALL { … }` dùng lại ống này cho dòng sau.
- **Dòng 36.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

## `Sorting.java`

*Lớp, 94 dòng, `query/cypher/operator/Sorting.java`.*

ORDER BY. Khi chỉ cần `most` dòng đầu thì bỏ dần những dòng chắc chắn không được chọn.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava), [`Clause`](cu-phap.md#clausejava), [`CypherValues`](gia-tri.md#cyphervaluesjava), [`QueryMemory`](gia-tri.md#querymemoryjava), [`RetainedMemory`](gia-tri.md#retainedmemoryjava), [`Row`](gia-tri.md#rowjava).

### Khai báo

```java 14
public final class Sorting implements RowConsumer {
    private static final int SPARE = 1000;
```

- **Dòng 14.** `implements`: [`RowConsumer`](#rowconsumerjava) (Nơi nhận các dòng mà mệnh đề phía trước đưa ra).
- **Dòng 15.** `private static final int SPARE = 1000;`: Không xếp lại sau mỗi dòng, mà để dư một lô rồi mới xếp và cắt.
- **Dòng 19.** `evaluator`: [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava). Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu.
- **Dòng 20.** `queryMemory`: [`QueryMemory`](gia-tri.md#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 21.** `retainedMemory`: [`RetainedMemory`](gia-tri.md#retainedmemoryjava). Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại.
- **Dòng 22.** `order`: danh sách có thứ tự.
- **Dòng 24.** `next`: [`RowConsumer`](#rowconsumerjava). Nơi nhận các dòng mà mệnh đề phía trước đưa ra.
- **Dòng 25.** `comparator`: cách so sánh hai thứ để sắp thứ tự.

### `Sorting.Entry`

```java 17
private record Entry(Row row, List<Object> keys, long size) {}
```

### `Sorting (tạo)`

- `most`: chỉ cần chừng này dòng đứng đầu

*Ai gọi: [`ProjectionBuilder.sort`](#projectionbuildersort).*

```java 29
public Sorting(
        ExpressionEvaluator evaluator,
        QueryMemory queryMemory,
        List<Clause.Order> order,
        long most,
        RowConsumer next) {
    this.evaluator = evaluator;
    this.queryMemory = queryMemory;
    this.retainedMemory = new RetainedMemory(queryMemory);
    this.order = order;
    this.most = most;
    this.next = next;
    this.comparator = this::compare;
}
```

### `Sorting.compare`

*Ai gọi: [`Sorting`](#sorting-tạo).*

```java 44
private int compare(Entry a, Entry b) {
    for (int i = 0; i < order.size(); i++) {
        boolean descending = order.get(i).descending();
        Object first = (descending ? b : a).keys.get(i);
        Object second = (descending ? a : b).keys.get(i);
        int sign = CypherValues.ORDER.compare(first, second);
        if (sign != 0) {
            return sign;
        }
    }
    return 0;
}
```

- **Dòng 47.** `Object first = (descending ? b : a).keys.get(i);`: Giá trị để so đã tính sẵn cho từng dòng, không tính lại mỗi lần so.
- **Dòng 50.** `if (sign != 0) {`: Khác nhau ở tiêu chí đầu thì khỏi xét tiêu chí sau.

### `Sorting.row`

*Làm theo lời hứa của [`RowConsumer.row`](#rowconsumerjava). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.row`](#distinctrowsrow), [`SkipLimit.row`](#skiplimitrow), [`Sorting.end`](#sortingend), [`BranchRunner.followLastEdges`](#branchrunnerfollowlastedges) và 19 chỗ khác.*

```java 57
@Override
public boolean row(Row row) {
    long mark = queryMemory.mark();
    List<Object> keys = new ArrayList<>();
    for (Clause.Order by : order) {
        keys.add(evaluator.value(by.value(), row));
    }
    entries.add(new Entry(row, keys, retainedMemory.row(row)));
    queryMemory.back(mark);
    if (most < Integer.MAX_VALUE / 4 && entries.size() > 2 * most + SPARE) {
        trim();
    }
    return true;
}
```

- **Dòng 57.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 59.** [`QueryMemory.mark`](gia-tri.md#querymemorymark): Đánh dấu lúc này, để sau đó `back` bỏ hết những gì được tạo ra từ đây.
- **Dòng 64.** [`RetainedMemory.row`](gia-tri.md#retainedmemoryrow): Giữ thêm một dòng.
- **Dòng 66.** `entries.size() > 2 * most + SPARE`: `ORDER BY … LIMIT 10` trên một triệu dòng chỉ giữ khoảng một nghìn dòng trong bộ nhớ. Tên kỹ thuật: *Top-N*.

### `Sorting.end`

*Làm theo lời hứa của [`RowConsumer.end`](#rowconsumerend). Ai gọi: [`Aggregation.end`](#aggregationend), [`AllRows.end`](#allrowsend), [`DistinctRows.end`](#distinctrowsend), [`EachRow.end`](#eachrowend), [`SkipLimit.end`](#skiplimitend), [`Interpreter.execute`](#interpreterexecute) và 6 chỗ khác.*

```java 72
@Override
public void end() {
    trim();
    for (Entry entry : entries) {
        if (!next.row(entry.row)) {
            break;
        }
    }
    retainedMemory.clear();
    entries.clear();
    next.end();
}
```

- **Dòng 76.** [`RowConsumer.row`](#rowconsumerjava): Trả về false khi không cần thêm dòng nào nữa.
- **Dòng 80.** [`RetainedMemory.clear`](gia-tri.md#retainedmemoryclear): Không giữ gì nữa.
- **Dòng 82.** [`RowConsumer.end`](#rowconsumerend): Báo là đã hết dòng.

### `Sorting.trim`

*Ai gọi: [`Sorting.row`](#sortingrow), [`Sorting.end`](#sortingend).*

```java 85
private void trim() {
    entries.sort(comparator);
    if (entries.size() <= most) {
        return;
    }
    List<Entry> extra = entries.subList((int) most, entries.size());
    extra.forEach(entry -> retainedMemory.drop(entry.size));
    extra.clear();
}
```

- **Dòng 92.** `extra.clear();`: `subList` là cái nhìn vào danh sách gốc, nên xóa nó là cắt đuôi danh sách gốc.

### `Sorting.evaluator`

```java 19
private final ExpressionEvaluator evaluator;
```

### `Sorting.queryMemory`

```java 20
private final QueryMemory queryMemory;
```

### `Sorting.retainedMemory`

```java 21
private final RetainedMemory retainedMemory;
```

### `Sorting.order`

```java 22
private final List<Clause.Order> order;
```

### `Sorting.most`

```java 23
private final long most;
```

### `Sorting.next`

```java 24
private final RowConsumer next;
```

### `Sorting.comparator`

```java 25
private final Comparator<Entry> comparator;
```

### `Sorting.entries`

```java 26
private final List<Entry> entries = new ArrayList<>();
```

# query: từ một dòng chữ tới một bảng kết quả

Người dùng gõ:

```text
MATCH (a:nguoi {ten: 'An'})-[:quen]->(b:nguoi)
WHERE b.tuoi > 30
RETURN b.ten, b.tuoi
ORDER BY b.tuoi DESC
LIMIT 5
```

Với máy, đó chỉ là một dãy chữ. Module này biến nó thành việc làm: hiểu câu, chọn cách tìm ít tốn nhất, tìm, rồi trình bày. Đây là module lớn nhất dự án, và cũng là chỗ học được nhiều nhất: bên trong là một **trình thông dịch** thu nhỏ, cùng cách làm với các hệ quản trị dữ liệu lớn.

Có hai ngôn ngữ:

| | Cypher | Gremlin |
|---|---|---|
| Kiểu viết | Vẽ hình cần tìm: `(a)-[:quen]->(b)` | Kể từng bước: `g.V().out('quen')` |
| Quen thuộc với | Người dùng Neo4j | Người dùng HugeGraph, JanusGraph |
| Ai chạy câu | **Tự viết từ đầu**, thư mục `cypher` | Thư viện Apache TinkerPop, dự án chỉ viết cầu nối, thư mục `gremlin` |

## Bản đồ thư mục

```text
query/
  package-info.java
  api/
    GraphQueries.java
    package-info.java
    QueryEngine.java
    QueryJournal.java
    QueryStatistics.java
    VertexSearch.java
  application/
    ExploreService.java
    QueryAnswer.java
    QueryEngines.java
    QueryLog.java
    QueryService.java
    QueryTask.java
    SavedQueryService.java
  cypher/
    CypherEngine.java
    check/
      AggregateCalls.java
      CypherSchemaCheck.java
      SemanticChecker.java
      VariableKind.java
    eval/
      Evaluator.java
      Functions.java
    match/
      EdgeWalker.java
      ExpressionEvaluator.java
      MatchPlace.java
      MultiStepWalk.java
      PathBinder.java
      PatternMatcher.java
      SearchSplitter.java
      ShortestPathFinder.java
      StartFinder.java
    operator/
      AggregateTotal.java
      Aggregation.java
      AllRows.java
      DistinctRows.java
      EachRow.java
      ResultSender.java
      RowConsumer.java
      SkipLimit.java
      Sorting.java
    plan/
      AccessPath.java
      AccessPathEstimator.java
      CostEstimator.java
      CountPlan.java
      Hop.java
      IndexAdvisor.java
      IndexHints.java
      LabelSizes.java
      MatchPlan.java
      PlanAdvisor.java
      PlanDraft.java
      Planner.java
      SearchStart.java
      ShortestPlanner.java
    profile/
      PlanOperation.java
      ProfileMeter.java
    run/
      Branch.java
      BranchRunner.java
      ClausePlanner.java
      Interpreter.java
      NestedQuery.java
      NextClause.java
      OperationRecorder.java
      ParallelSegment.java
      Projection.java
      ProjectionBuilder.java
      QueryContext.java
      QueryPipeline.java
      ReadClauseBuilder.java
      WriteClauseBuilder.java
      WriteClauses.java
    syntax/
      Clause.java
      CypherParser.java
      Expr.java
      ExpressionParser.java
      ExprText.java
      ExprVariables.java
      Pattern.java
      PatternParser.java
      Procedure.java
      Token.java
      TokenReader.java
      ValueParser.java
    value/
      CypherValues.java
      ExactSum.java
      Node.java
      QueryMemory.java
      Relationship.java
      RetainedMemory.java
      Row.java
  domain/
    QueryHistory.java
    QueryShape.java
    SavedQuery.java
    Surroundings.java
    VertexExpansion.java
  gremlin/
    GremlinEdge.java
    GremlinEngine.java
    GremlinFeatures.java
    GremlinGraph.java
    GremlinProfile.java
    GremlinProperties.java
    GremlinResults.java
    GremlinSchemaCheck.java
    GremlinVertex.java
    LabelCountStep.java
    SearchService.java
    SearchStep.java
    SearchStrategy.java
  model/
    Language.java
    package-info.java
    Path.java
    Query.java
    QueryPlan.java
  persistence/
    QueryHistoryRepository.java
    SavedQueryRepository.java
  search/
    NameSearch.java
  web/
    ExploreController.java
    QueryController.java
    SavedQueryController.java
```

| Thư mục | Trả lời câu hỏi |
|---|---|
| `api` | Module khác được nhờ những gì? |
| `model` | Một câu, một đường đi, một kế hoạch trông ra sao? |
| `application` | Ai điều phối: giới hạn, lịch sử, chạy nền, trình bày? |
| `domain`, `persistence` | Một dòng lịch sử, một câu đã lưu trông ra sao, cất ở bảng nào? |
| `web` | Địa chỉ HTTP nào? |
| `cypher/syntax` | Câu này viết gì? (chữ thành cây) |
| `cypher/check` | Tên biến, tên loại, tên thuộc tính có thật không? |
| `cypher/plan` | Nên tìm theo thứ tự nào? (cây thành kế hoạch) |
| `cypher/match` | Đi tìm mẫu `(a)-[r]->(b)` trong đồ thị thế nào? |
| `cypher/run` | Nối các bước lại và chạy ra sao? (kế hoạch thành dòng kết quả) |
| `cypher/operator` | Gộp nhóm, xếp, cắt trang từng dòng thế nào? |
| `cypher/eval` | `b.tuoi > 30` tính ra sao? |
| `cypher/profile` | Mỗi bước đọc bao nhiêu, tốn bao lâu? |
| `cypher/value` | Trong Cypher, thế nào là bằng nhau, lớn hơn, null? |
| `gremlin` | Nối TinkerPop với kho của mình như thế nào? |
| `search` | Gõ "nguyen van a" thì ra ai? |

## Đường đi của câu Cypher ở trên

### Chặng 1: vào cửa

```text
QueryController.cypher        ← HTTP, kiểm quyền @Allow.GraphRunner
 └► QueryService.run          ← mở sổ lịch sử, hỏi giới hạn
     └► QueryLog.record       ← bấm giờ
         └► ExecutionService.runNow     ← module execution: xếp hàng, đặt giới hạn, mở giao dịch
             └► QueryEngines.run        ← ngôn ngữ nào?
                 └► CypherEngine.run    ← Cypher
```

### Chặng 2: chữ thành từ

[`Token`](query/cu-phap.md#tokenjava) cắt câu thành từng từ, mỗi từ nhớ mình ở dòng nào, cột nào:

```text
MATCH · ( · a · : · nguoi · { · ten · : · 'An' · } · ) · - · [ · : · quen · ] · - · > · …
```

### Chặng 3: từ thành cây

[`CypherParser`](query/cu-phap.md#cypherparserjava) đọc dãy từ và dựng cây. Mỗi quy tắc của ngôn ngữ là một hàm:

```text
Statement
 ├─ Match
 │   ├─ Pattern: Node a [nguoi] {ten: 'An'}  ─Edge [quen] OUT─  Node b [nguoi]
 │   └─ where: GT( PropertyOf(b, tuoi), Literal 30 )
 └─ Project (RETURN)
     ├─ columns: b.ten, b.tuoi
     ├─ order: b.tuoi giảm dần
     └─ limit: 5
```

Cây được khai báo ở [`Clause`](query/cu-phap.md#clausejava), [`Expr`](query/cu-phap.md#exprjava) và [`Pattern`](query/cu-phap.md#patternjava).

### Chặng 4: kiểm ý nghĩa

Đúng văn phạm chưa chắc đã có nghĩa. [`SemanticChecker`](query/cu-phap.md#semanticcheckerjava) hỏi schema: có loại `nguoi` không, có thuộc tính `tuoi` không, biến `b` đã có chưa. Gõ nhầm `tuoii` thì báo lỗi ngay, thay vì trả về bảng trống làm người dùng tưởng không có dữ liệu.

### Chặng 5: chọn đường

[`Planner`](query/ke-hoach.md#plannerjava) cân nhắc:

| Bắt đầu từ | Ước lượng | Chọn |
|---|---|---|
| `a` có tên An, nhờ chỉ mục | 1 đỉnh, rồi 20 cạnh | ✓ |
| `b` trên 30 tuổi | 60.000 đỉnh, rồi đi ngược về | |
| Mọi cạnh `quen` | 400.000 cạnh | |

Kết quả là một [`MatchPlan`](query/ke-hoach.md#matchplanjava): tìm `a` → đi theo `quen` tới `b` → lọc `b.tuoi > 30`. (Các con số ở đây là ví dụ.) Bấm **Xem cách chạy** trên màn hình truy vấn là thấy đúng bảng này.

### Chặng 6: chạy

[`Interpreter`](query/chay.md#interpreterjava) nối các bước thành ống, rồi đẩy từng dòng qua:

```text
        a=An            a=An,b=Bình     ten=Bình,tuoi=41      giữ 5 dòng đầu      5 dòng
PatternMatcher ────► đi cạnh ────────► lọc ────────► tính cột ────────► xếp ────────► LIMIT ───► QueryAnswer
        ◄───────────────────────── "đủ rồi" đi ngược lại ─────────────────────────────
```

Tìm là việc của [`PatternMatcher`](query/tim-mau.md#patternmatcherjava). Tính `b.tuoi > 30` là việc của [`Evaluator`](query/gia-tri.md#evaluatorjava). Xếp là [`Sorting`](query/chay.md#sortingjava), gộp nhóm là [`Aggregation`](query/chay.md#aggregationjava).

### Chặng 7: trình bày

[`QueryAnswer`](query/hop-dong.md#queryanswerjava) nhận từng dòng và gom thành ba dạng cho ba thẻ trên màn hình: hình, bảng, JSON. Xong thì giao dịch đóng, [`QueryLog`](query/hop-dong.md#querylogjava) ghi một dòng lịch sử.

## Câu có ghi thì khác gì

1. Vừa thấy có lệnh ghi, [`Interpreter`](query/chay.md#interpreterjava) gọi `data.editor()`. Nếu đang trong giao dịch chỉ đọc thì cả câu dừng và chạy lại trong giao dịch ghi. Xem [`WriteNeeded`](execution/hop-dong.md#writeneededjava).
2. Mỗi mệnh đề phải **xong hết mọi dòng** rồi mới tới mệnh đề sau. Đọc tới đâu ghi tới đó thì `MATCH (a) CREATE (b)` sẽ gặp lại chính những đỉnh nó vừa tạo, và chạy mãi.
3. Đụng độ với người khác thì cả câu được làm lại. Vì vậy trong khi chạy không được gửi thư hay gọi máy khác.

## Câu nặng chạy trên nhiều lõi

[`ParallelSegment`](query/chay.md#parallelsegmentjava) cắt việc tìm thành nhiều phần, [`ParallelExecutor`](execution/hop-dong.md#parallelexecutorjava) cho nhiều luồng cùng làm, và luồng chính ghép lại **theo đúng thứ tự**. Kết quả, thứ tự dòng, số lần đọc và cả lỗi đều giống hệt khi chạy một luồng. Muốn tắt để tìm lỗi: `graph.query.parallel=1` trong `application.properties`.

## Gremlin: mẫu Adapter

TinkerPop định nghĩa sẵn giao diện `Graph`, `Vertex`, `Edge`. Ta viết [`GremlinGraph`](query/gremlin.md#gremlingraphjava), [`GremlinVertex`](query/gremlin.md#gremlinvertexjava), [`GremlinEdge`](query/gremlin.md#gremlinedgejava) làm theo, bên trong chuyển sang [`LimitedGraphSession`](execution/hop-dong.md#limitedgraphsessionjava). TinkerPop tưởng đang chạy trên một đồ thị của nó.

Chỉ nối như vậy thì chạy được nhưng chậm, vì `g.V().has('ten','An')` sẽ mở mọi đỉnh. [`SearchStrategy`](query/gremlin.md#searchstrategyjava) sửa câu trước khi chạy, để điều kiện đi vào chỉ mục.

## Bốn lớp giữ an toàn

| Nguy cơ | Lớp chặn |
|---|---|
| Câu quá nặng làm đứng máy chủ | `ExecutionBudget` của [`execution`](execution.md) đếm giờ và số lần đọc; [`QueryMemory`](query/gia-tri.md#querymemoryjava) đếm bộ nhớ |
| Chèn lệnh qua giá trị (*injection*) | Tham số vào cây như giá trị, không bao giờ được đọc như mã: [`ValueParser.parameter`](query/cu-phap.md#valueparserparameter) |
| Chạy mã tùy ý qua Gremlin | Dùng văn phạm Gremlin riêng, không dùng Groovy: [`GremlinEngine`](query/gremlin.md#gremlinenginejava) |
| AI viết câu xóa dữ liệu | Xem cây cú pháp trước, rồi vẫn chạy trong giao dịch chỉ đọc: [`QueryService.read`](query/hop-dong.md#queryserviceread) |

## Muốn sửa thì đụng vào đâu

| Muốn | Mở |
|---|---|
| Thêm một hàm Cypher, ví dụ đếm số từ của một chuỗi | [`Functions`](query/gia-tri.md#functionsjava): thêm một dòng. Hàm **gộp nhiều dòng** thì thêm vào [`SemanticChecker`](query/cu-phap.md#semanticcheckerjava) (`AGGREGATES`) và `Total` trong [`Aggregation`](query/chay.md#aggregationjava) |
| Thêm một mệnh đề | [`Clause`](query/cu-phap.md#clausejava) (khai báo), [`CypherParser.clause`](query/cu-phap.md#cypherparserclause) (đọc), rồi trình biên dịch chỉ ra mọi `switch` còn thiếu |
| Thêm một phép so | [`Expr`](query/cu-phap.md#exprjava), [`CypherParser`](query/cu-phap.md#cypherparserjava), [`Evaluator`](query/gia-tri.md#evaluatorjava), [`ExprText`](query/cu-phap.md#exprtextjava), và [`IndexHints`](query/ke-hoach.md#indexhintsjava) nếu chỉ mục giúp được |
| Câu chọn sai đường | Chạy `PROFILE`, so cột ước lượng với cột thật. Lệch ở đâu thì sửa phần ước lượng của [`Planner`](query/ke-hoach.md#plannerjava) |
| Đổi giới hạn thời gian, số dòng | `application.properties`, không sửa mã |
| Thêm ngôn ngữ thứ ba | Một lớp cài đặt [`QueryEngine`](query/hop-dong.md#queryenginejava), một dòng trong [`Language`](query/hop-dong.md#languagejava) |
| Đổi câu báo lỗi | Tìm đúng câu tiếng Việt đó trong mã |

## Năm cái bẫy

1. **`null` không bằng gì cả, kể cả null.** Dùng [`CypherValues`](query/gia-tri.md#cyphervaluesjava) để so, đừng dùng `equals` của Java.
2. **Trả về `true` nghĩa là "cứ đưa tiếp", không phải "dòng này đạt".** Dòng bị lọc bỏ vẫn trả về `true`.
3. **`end()` phải trả nơi nhận về như lúc đầu.** Trong `CALL { … }`, cùng một ống chạy lại cho mỗi dòng. Quên xóa một biến đếm là dòng thứ hai ra sai.
4. **Phần dựng chạy một lần, phần trong lambda chạy mỗi dòng.** Đừng hỏi schema hay tạo biểu thức chính quy trong lambda.
5. **[`PatternMatcher`](query/tim-mau.md#patternmatcherjava) có hai cách làm cùng một việc**, một cho một luồng, một cho nhiều luồng. Sửa luật tìm thì chạy lại `RandomPatternTest` và `ParallelQueryTest`.

## Kiểm thử của module này

| Lớp | Kiểm gì |
|---|---|
| `CypherTest`, `GremlinTest` | Từng tính năng của hai ngôn ngữ |
| `PlanTest` | Kế hoạch được chọn có đúng không |
| `ParallelQueryTest` | Nhiều luồng ra kết quả giống một luồng |
| `RandomPatternTest`, `RandomPermissionTest` | Sinh câu ngẫu nhiên rồi đối chiếu với một cách tính khác, chậm mà chắc, để tìm lỗi không ai nghĩ ra |
| `HeavyQueryTest`, `QueryLimitTest` | Câu nặng bị dừng đúng lúc |
| `ReadOnlyTest` | Câu của AI không ghi được |

## Mã nguồn từng dòng

- [Hợp đồng, API và dịch vụ](query/hop-dong.md): 22 file, thư mục `query`, `query/api`, `query/model`, `query/web`, `query/application`.
- [Lịch sử, câu đã lưu và tìm nhanh](query/lich-su.md): 8 file, thư mục `query/domain`, `query/persistence`, `query/search`.
- [Cypher: đọc câu và kiểm tra nghĩa](query/cu-phap.md): 17 file, thư mục `query/cypher`, `query/cypher/syntax`, `query/cypher/check`.
- [Cypher: lập kế hoạch](query/ke-hoach.md): 16 file, thư mục `query/cypher/plan`, `query/cypher/profile`.
- [Cypher: đi tìm mẫu](query/tim-mau.md): 9 file, thư mục `query/cypher/match`.
- [Cypher: chạy](query/chay.md): 24 file, thư mục `query/cypher/run`, `query/cypher/operator`.
- [Cypher: tính biểu thức và giá trị](query/gia-tri.md): 9 file, thư mục `query/cypher/eval`, `query/cypher/value`.
- [Gremlin](query/gremlin.md): 13 file, thư mục `query/gremlin`.

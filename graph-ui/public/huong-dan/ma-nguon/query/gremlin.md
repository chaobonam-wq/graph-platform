# Gremlin

Thuộc module [`query`](../query.md).

Trang này có 13 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`GremlinEdge.java`](#gremlinedgejava) | Lớp | Cạnh theo cách nhìn của TinkerPop. |
| [`GremlinEngine.java`](#gremlinenginejava) | Bean | Chạy câu Gremlin bằng TinkerPop. |
| [`GremlinFeatures.java`](#gremlinfeaturesjava) | Record | Nói cho TinkerPop biết đồ thị này làm được gì. |
| [`GremlinGraph.java`](#gremlingraphjava) | Lớp | Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter). |
| [`GremlinProfile.java`](#gremlinprofilejava) | Lớp | Đổi số đo của bước `profile()` thành cùng một dạng với PROFILE của Cypher, để người dùng chỉ phải học một cách đọc. |
| [`GremlinProperties.java`](#gremlinpropertiesjava) | Lớp | Thuộc tính theo cách nhìn của TinkerPop. |
| [`GremlinResults.java`](#gremlinresultsjava) | Lớp | Đổi kết quả của TinkerPop thành những kiểu mà miền query trình bày được. |
| [`GremlinSchemaCheck.java`](#gremlinschemacheckjava) | Lớp | Đi dọc câu Gremlin do AI viết để tìm chỗ chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hỏi thuộc tính mà loại đó không có, dùng bước của đỉnh khi đang đứng ở cạnh. |
| [`GremlinVertex.java`](#gremlinvertexjava) | Lớp | Đỉnh theo cách nhìn của TinkerPop. |
| [`LabelCountStep.java`](#labelcountstepjava) | Lớp | Đếm đỉnh hoặc cạnh theo loại mà không đọc nội dung của chúng. |
| [`SearchService.java`](#searchservicejava) | Lớp | Tìm đỉnh theo từ, dùng chỉ mục SEARCH: `g.call('search', ['label': 'người', 'key': 'tên', 'text': 'nguyen'])`. |
| [`SearchStep.java`](#searchstepjava) | Lớp | Bước V() hoặc E() đã gộp các điều kiện has() đứng sau, để tìm bằng chỉ mục. |
| [`SearchStrategy.java`](#searchstrategyjava) | Lớp | Sửa câu trước khi TinkerPop chạy: chặn bước không được phép, kiểm tra tên loại và tên thuộc tính, và gộp các bước has() vào bước tìm đứng ngay trước để tìm được bằng chỉ mục thay vì đọc hết đồ thị. |

## `GremlinEdge.java`

*Lớp, 91 dòng, `query/gremlin/GremlinEdge.java`.*

Cạnh theo cách nhìn của TinkerPop.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự).
- Ngôn ngữ Gremlin (TinkerPop): `Direction` (hướng ra, vào, cả hai), `Edge` (cạnh), `Graph` (cả đồ thị, nhìn từ phía Gremlin), `Property` (một thuộc tính), `Vertex` (đỉnh), `ElementHelper` (tiện ích cho đỉnh và cạnh).

### Khai báo

```java 15
final class GremlinEdge implements Edge {
    private final GremlinGraph graph;
    private vn.graphplatform.graphdata.model.Edge loaded;

    GremlinEdge(GremlinGraph graph, vn.graphplatform.graphdata.model.Edge edge) {
        this.graph = graph;
        this.loaded = edge;
    }
```

- **Dòng 15.** `implements`: `Edge` (cạnh).
- **Dòng 16.** `graph`: [`GremlinGraph`](#gremlingraphjava). Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter). `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 20.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `GremlinEdge.data`

*Ai gọi: [`GremlinEdge.properties`](#gremlinedgeproperties), [`GremlinResults.plain`](#gremlinresultsplain).*

```java 24
vn.graphplatform.graphdata.model.Edge data() {
    return loaded = graph.data.current(loaded);
}
```

- **Dòng 25.** [`LimitedGraphSession.current`](../execution/hop-dong.md#limitedgraphsessioncurrent-2): Như `current()`, với cạnh.

### `GremlinEdge.vertices`

*Ai gọi: thư viện, qua `Edge.vertices`.*

```java 28
@Override
public Iterator<Vertex> vertices(Direction direction) {
    Vertex source = new GremlinVertex(graph, loaded.source(), loaded.sourceLabel());
    Vertex target = new GremlinVertex(graph, loaded.target(), loaded.targetLabel());
    return switch (direction) {
        case OUT -> List.of(source).iterator();
        case IN -> List.of(target).iterator();
        case BOTH -> List.of(source, target).iterator();
    };
}
```

- **Dòng 28.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 30.** Tạo đỉnh "chưa đọc", chỉ có ID và loại.
- **Dòng 32.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 33.** `of` của `List`: danh sách ghi sẵn, không sửa được. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `GremlinEdge.properties`

*Ai gọi: thư viện, qua `Edge.properties`.*

```java 39
@Override
@SuppressWarnings("unchecked")
public <V> Iterator<Property<V>> properties(String... keys) {
    List<Property<V>> found = new ArrayList<>();
    data().properties().forEach((key, value) -> {
        if (GremlinProperties.wanted(key, keys)) {
            found.add(new GremlinProperties.OfEdge<>(this, key, (V) GremlinGraph.shown(value)));
        }
    });
    return found.iterator();
}
```

- **Dòng 40.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 41.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 43.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 44.** [`GremlinProperties.wanted`](#gremlinpropertieswanted): Có đọc thuộc tính này không; không nêu tên nào thì đọc hết.
- **Dòng 45.** [`GremlinGraph.shown`](#gremlingraphshown): TinkerPop tính toán ngày giờ bằng OffsetDateTime.

### `GremlinEdge.property`

*Ai gọi: [`GremlinProperties.OfEdge.remove`](#gremlinpropertiesofedgeremove).*

```java 51
@Override
public <V> Property<V> property(String key, V value) {
    loaded = graph.data.editor().updateEdge(loaded.id(), Collections.singletonMap(key, GremlinGraph.stored(value)));
    return value == null ? Property.empty() : new GremlinProperties.OfEdge<>(this, key, value);
}
```

- **Dòng 53.** [`GraphWriteSession.updateEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó. [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor): Để ghi.
- **Dòng 54.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `GremlinEdge.remove`

*Ai gọi: thư viện, qua `Element.remove`.*

```java 57
@Override
public void remove() {
    graph.data.editor().removeEdge(loaded.id());
}
```

- **Dòng 59.** [`GraphWriteSession.removeEdge`](../graphdata/hop-dong.md#graphwritesessionjava): Trả về false nếu không có cạnh này.

### `GremlinEdge.id`

*Ai gọi: [`GremlinResults.name`](#gremlinresultsname), [`GremlinGraph.vertices`](#gremlingraphvertices), [`GremlinGraph.edges`](#gremlingraphedges), [`GremlinVertex.addEdge`](#gremlinvertexaddedge). Kiểm thử gọi thẳng: `GremlinTest`.*

```java 62
@Override
public Object id() {
    return loaded.id().toString();
}
```

### `GremlinEdge.label`

*Ai gọi: thư viện, qua `Element.label`. Kiểm thử gọi thẳng: `GremlinTest`.*

```java 67
@Override
public String label() {
    return loaded.label();
}
```

### `GremlinEdge.graph`

*Ai gọi: thư viện, qua `Element.graph`.*

```java 72
@Override
public Graph graph() {
    return graph;
}
```

### `GremlinEdge.equals`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 77
@Override
public boolean equals(Object other) {
    return ElementHelper.areEqual(this, other);
}
```

### `GremlinEdge.hashCode`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 82
@Override
public int hashCode() {
    return ElementHelper.hashCode(this);
}
```

### `GremlinEdge.toString`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 87
@Override
public String toString() {
    return "e[" + loaded.id() + "]";
}
```

## `GremlinEngine.java`

*Bean, 270 dòng, `query/gremlin/GremlinEngine.java`.*

Chạy câu Gremlin bằng TinkerPop. Câu được đọc theo văn phạm gremlin-lang chứ không phải như một đoạn mã Groovy, nên không thể gọi tới mã Java hay hệ điều hành của máy chủ.

**Gremlin** là ngôn ngữ đi từng bước: `g.V().has('ten','An').out('quen').values('ten')`. Dự án không tự viết bộ máy cho nó mà dùng thư viện **Apache TinkerPop**, và chỉ viết phần cầu nối.

An toàn: nhiều hệ thống khác chạy Gremlin như mã Groovy, tức là người gõ câu chạy được **mọi thứ** trên máy chủ. Ở đây câu được đọc theo văn phạm riêng của Gremlin, không có chỗ nào gọi được mã Java.

**Mượn từ thư viện**

- Ngày giờ: `DateTimeException` (ngày giờ không hợp lệ).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `NoSuchElementException` (hỏi phần tử tiếp khi đã hết), `Optional` (có thể có, có thể không, thay cho trả về null), `Set` (tập hợp không trùng).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).
- Bộ tách từ: `CharStreams` (đưa chuỗi vào bộ tách từ), `Token` (một từ đã tách ra).
- Ngôn ngữ Gremlin (TinkerPop): `GremlinAntlrToJava` (đổi câu Gremlin thành các bước chạy), `GremlinBaseVisitor` (khung để đi qua cây cú pháp), `GremlinLexer` (tách câu thành từ), `GremlinParser` (dựng cây cú pháp), `GremlinParserException` (câu Gremlin viết sai), `GremlinQueryParser` (đọc cả câu trong một lời gọi), `DefaultVariableResolver` (bản thay tham số có sẵn), `VariableResolverException` (thiếu tham số), `Traversal` (cả câu, gồm nhiều bước), `GraphTraversalSource` (chữ `g` ở đầu mọi câu), `FailException` (câu có bước `fail` và đã chạy tới đó), `TraversalInterruptedException` (câu bị dừng giữa chừng), `TraversalMetrics` (số đo của cả câu), `EmptyGraph` (đồ thị rỗng để đọc câu mà chưa chạy).

**Dùng của dự án:** [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`WriteNeeded`](../execution/hop-dong.md#writeneededjava), [`QueryEngine`](hop-dong.md#queryenginejava), [`Language`](hop-dong.md#languagejava), [`Query`](hop-dong.md#queryjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 46
@Component
class GremlinEngine implements QueryEngine {
    private static final Pattern POSITION =
            Pattern.compile("at line (\\d+), character position at (\\d+), error message : (.*)", Pattern.DOTALL);
    private static final Pattern SYNTAX = Pattern.compile(
            "(?s)^(?:no viable alternative at input|mismatched input|extraneous input|token recognition "
                    + "error at:|missing .{1,60} at) '(.*?)'(?: expecting .*)?$");
    private static final Pattern LAST_WORD = Pattern.compile("[\\p{L}\\p{N}_]+$");
    private static final Pattern CAST = Pattern.compile(
            "class (?:\\w+[.$])*(?:Gremlin)?(\\w+) cannot be cast to class (?:\\w+[.$])*(\\w+).*", Pattern.DOTALL);
    /** Từ khóa của những bước ghi vào đồ thị hoặc ra file. Tên nằm trong dấu nháy không bị nhầm với chúng. */
    private static final Set<Integer> WRITES = Set.of(
            GremlinLexer.K_ADDV,
            GremlinLexer.K_ADDE,
            GremlinLexer.K_MERGEV,
            GremlinLexer.K_MERGEE,
            GremlinLexer.K_PROPERTY,
            GremlinLexer.K_DROP,
            GremlinLexer.K_IO,
            GremlinLexer.K_TX);

    private static final Pattern CLASS_NAME =
            Pattern.compile("(?:class )?\\b(?:[a-z]\\w*\\.){2,}(?:\\w+\\$)?([A-Z]\\w*)");
```

- **Dòng 46.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 47.** `implements`: [`QueryEngine`](hop-dong.md#queryenginejava) (Hiểu và chạy một ngôn ngữ truy vấn).
- **Dòng 48.** `POSITION`: mẫu chữ đã biên dịch. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 49.** `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.
- **Dòng 57.** `private static final Set<Integer> WRITES`: So theo **loại từ** do bộ tách từ trả về, không tìm chữ trong câu. Người tên "drop" nằm trong dấu nháy không bị nhầm. `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `GremlinEngine.language`

*Làm theo lời hứa của [`QueryEngine.language`](hop-dong.md#queryenginejava). Ai gọi: [`CypherFilter`](../algorithm/may-toan-do-thi.md#cypherfilter-tạo), [`QueryEngines`](hop-dong.md#queryengines-tạo). Kiểm thử gọi thẳng: `Lab`, `SpeedCheck`.*

```java 70
@Override
public Language language() {
    return Language.GREMLIN;
}
```

- **Dòng 70.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GremlinEngine.run`

*Làm theo lời hứa của [`QueryEngine.run`](hop-dong.md#queryenginejava). Ai gọi: [`CypherFilter.run`](../algorithm/may-toan-do-thi.md#cypherfilterrun), [`QueryEngines.run`](hop-dong.md#queryenginesrun). Kiểm thử gọi thẳng: `Lab`, `SpeedCheck`.*

```java 75
@Override
public void run(LimitedGraphSession data, Query query, Output output) {
    GremlinGraph graph = new GremlinGraph(data);
    try {
        Object result = GremlinQueryParser.parse(query.text(), new Script(graph.traversal(), query.parameters()));
        send(result, data, output);
    } catch (StackOverflowError e) {
        throw bad("Câu Gremlin lồng nhau quá sâu");
    } catch (RuntimeException e) {
        throw explain(e, data);
    }
}
```

- **Dòng 79.** Đọc câu và dựng thành chuỗi bước. Chưa chạy bước nào cho tới khi có người lấy kết quả.
- **Dòng 81.** `} catch (StackOverflowError e) {`: Câu lồng hàng nghìn dấu ngoặc làm tràn ngăn xếp. Bắt được và báo, máy chủ không sao. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 84.** [`GremlinEngine.explain`](#gremlinengineexplain): Đổi lỗi của TinkerPop thành lỗi người viết câu đọc hiểu được.

### `GremlinEngine.verify`

Ba vòng kiểm: đúng văn phạm, không có bước ghi, và hợp với schema.

*Làm theo lời hứa của [`QueryEngine.verify`](hop-dong.md#queryenginejava). Ai gọi: [`QueryEngines.verify`](hop-dong.md#queryenginesverify).*

```java 88
@Override
public Query verify(LimitedGraphSession data, Query query) {
    try {
        // Chỉ dựng cây cú pháp, vì phải biết câu không ghi gì rồi mới dựng tới các bước.
        GremlinQueryParser.parse(query.text(), new GremlinBaseVisitor<>());
    } catch (StackOverflowError e) {
        throw bad("Câu Gremlin lồng nhau quá sâu");
    } catch (RuntimeException e) {
        throw explain(e, data);
    }
    for (Token token : new GremlinLexer(CharStreams.fromString(query.text())).getAllTokens()) {
        check(
                !WRITES.contains(token.getType()),
                "Câu Gremlin này có bước ghi '%s'. %s%s",
                token.getText(),
                ExecutionService.READ_ONLY,
                token.getType() == GremlinLexer.K_PROPERTY
                        ? ". Muốn lọc theo thuộc tính thì dùng has('tên thuộc tính', giá trị)"
                        : "");
    }
    fit(data, query);
    return query;
}
```

- **Dòng 98.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 99.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 108.** [`GremlinEngine.fit`](#gremlinenginefit): Dựng các bước trên một đồ thị rỗng: nhiều lỗi chỉ lộ ra lúc dựng, mà dù câu có next() thì cũng không đọc gì của đồ thị thật.

### `GremlinEngine.fit`

Dựng các bước trên một đồ thị rỗng: nhiều lỗi chỉ lộ ra lúc dựng, mà dù câu có next() thì cũng không đọc gì của đồ thị thật.

*Ai gọi: [`GremlinEngine.verify`](#gremlinengineverify).*

```java 116
private static void fit(LimitedGraphSession data, Query query) {
    try {
        Object result = GremlinQueryParser.parse(
                query.text(), new Script(EmptyGraph.instance().traversal(), query.parameters()));
        if (result instanceof Traversal<?, ?> traversal) {
            GremlinSchemaCheck.check(data.schema(), traversal.asAdmin());
        }
    } catch (NoSuchElementException _) {
        // Câu có next() thì trên đồ thị rỗng không lấy ra được gì, chứ không phải viết sai.
    } catch (RuntimeException e) {
        throw explain(e, data);
    }
}
```

- **Dòng 119.** `EmptyGraph.instance().traversal()`: Dựng câu trên đồ thị rỗng của TinkerPop. Nhiều lỗi chỉ lộ ra lúc dựng.
- **Dòng 120.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 123.** `} catch (NoSuchElementException _) {`: Đồ thị rỗng thì `next()` không lấy được gì. Đó không phải lỗi của câu.

### `GremlinEngine.Script`

Một đoạn có thể gồm nhiều câu. TinkerPop chỉ chạy câu cuối, còn ở đây câu nào cũng được chạy, theo thứ tự.

```java 131
private static final class Script extends GremlinAntlrToJava {
```

- **Dòng 131.** `extends GremlinAntlrToJava`: thừa hưởng từ thư viện: đổi câu Gremlin thành các bước chạy.

### `GremlinEngine.Script (tạo)`

*Ai gọi: [`GremlinEngine.run`](#gremlinenginerun), [`GremlinEngine.fit`](#gremlinenginefit).*

```java 132
Script(GraphTraversalSource g, Map<String, Object> parameters) {
    super(g, new DefaultVariableResolver(parameters));
}
```

### `GremlinEngine.Script.visitQueryList`

Mẫu *Visitor*: bộ đọc câu đi qua từng phần của cây cú pháp và gọi hàm tương ứng. Ở đây chỉ sửa một hàm, để đoạn có nhiều câu thì câu nào cũng chạy.
Một đoạn Gremlin có nhiều câu cách nhau bằng dấu chấm phẩy. Chỉ câu cuối trả kết quả.

*Ai gọi: thư viện, qua `GremlinAntlrToJava.visitQueryList`.*

```java 136
@Override
public Object visitQueryList(GremlinParser.QueryListContext script) {
    Object result = null;
    for (GremlinParser.QueryContext query : script.query()) {
        if (result instanceof Traversal<?, ?> before) {
            finish(before);
        }
        result = visitQuery(query);
    }
    return result;
}
```

- **Dòng 140.** `if (result instanceof Traversal<?, ?> before) {`: Gremlin **lười**: chưa ai lấy kết quả thì chưa làm gì. Câu trước là câu thêm đỉnh mà không chạy cho hết thì đỉnh không được thêm.

### `GremlinEngine.Script.finish`

*Ai gọi: [`GremlinEngine.Script.visitQueryList`](#gremlinenginescriptvisitquerylist).*

```java 148
private static void finish(Traversal<?, ?> traversal) {
    while (traversal.hasNext()) {
        traversal.next();
    }
    close(traversal);
}
```

### `GremlinEngine.send`

*Ai gọi: [`GremlinEngine.run`](#gremlinenginerun).*

```java 156
private static void send(Object result, LimitedGraphSession data, Output output) {
    GremlinResults results = new GremlinResults(data.budget());
    switch (result) {
        case null -> {}
        case GraphTraversalSource _ -> throw bad("Câu mới chỉ có g, hãy viết tiếp, ví dụ g.V().limit(10)");
        case Traversal<?, ?> traversal -> {
            send(traversal, results, data, output);
            close(traversal);
        }
        case Iterator<?> items -> send(items, results, data, output);
        case List<?> items -> send(items.iterator(), results, data, output);
        case Optional<?> item -> send(item.stream().iterator(), results, data, output);
        case String text when text.isEmpty() -> {}
        default -> send(List.of(result).iterator(), results, data, output);
    }
}
```

- **Dòng 160.** `case GraphTraversalSource _ -> throw bad(`: Người mới hay gõ mỗi chữ `g`. Nói luôn cho họ cách viết tiếp.
- **Dòng 167.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.

### `GremlinEngine.send (2)`

*Ai gọi: [`GremlinEngine.send`](#gremlinenginesend).*

```java 173
private static void send(Iterator<?> items, GremlinResults results, LimitedGraphSession data, Output output) {
    boolean wanted = true;
    // Câu ghi phải chạy tới hết, kể cả khi đã đủ kết quả để hiện.
    while ((wanted || data.writing()) && items.hasNext()) {
        Object item = items.next();
        data.budget().step();
        if (item instanceof TraversalMetrics metrics) {
            output.plan(GremlinProfile.of(metrics));
            continue;
        }
        if (wanted) {
            wanted = output.row(Collections.singletonList(results.plain(item)));
        }
    }
}
```

- **Dòng 176.** `while ((wanted || data.writing()) && items.hasNext())`: Câu chỉ đọc thì đủ kết quả là dừng. Câu ghi mà dừng giữa chừng thì chỉ thêm được một nửa số đỉnh.
- **Dòng 178.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.
- **Dòng 180.** [`QueryEngine.Output.plan`](hop-dong.md#queryengineoutputplan): Câu được chạy thế nào, khi người viết hỏi bằng EXPLAIN hoặc PROFILE.
- **Dòng 181.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 184.** [`QueryEngine.Output.row`](hop-dong.md#queryengineoutput): Trả về false khi đã đủ kết quả; từ đó các dòng gửi thêm đều bị bỏ qua.

### `GremlinEngine.close`

*Ai gọi: [`GremlinEngine.Script.finish`](#gremlinenginescriptfinish), [`GremlinEngine.send`](#gremlinenginesend).*

```java 189
private static void close(Traversal<?, ?> traversal) {
    try {
        traversal.close();
    } catch (RuntimeException e) {
        throw e;
    } catch (Exception e) {
        throw new IllegalStateException(e);
    }
}
```

- **Dòng 192.** `} catch (RuntimeException e) {`: `close()` khai báo ném mọi loại `Exception`. Lỗi thường thì cho đi tiếp, lỗi bắt buộc khai báo thì bọc lại.

### `GremlinEngine.explain`

Đổi lỗi của TinkerPop thành lỗi người viết câu đọc hiểu được.

*Ai gọi: [`GremlinEngine.run`](#gremlinenginerun), [`GremlinEngine.verify`](#gremlinengineverify), [`GremlinEngine.fit`](#gremlinenginefit).*

```java 200
private static RuntimeException explain(RuntimeException error, LimitedGraphSession data) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
        if (cause instanceof DomainException || cause instanceof WriteNeeded) {
            return (RuntimeException) cause;
        }
    }
    return switch (error) {
        case TraversalInterruptedException _ -> data.budget().timeout();
        case GremlinParserException _ -> wrong(readable(error));
        case VariableResolverException _ ->
            bad(
                    "Chưa có giá trị cho tham số trong câu Gremlin: %s",
                    error.getMessage().replaceFirst(".* ", ""));
        case FailException _ -> bad("Câu Gremlin tự dừng: %s", error.getMessage());
        case NoSuchElementException _ -> bad("Câu Gremlin không có kết quả nào để lấy ra");
        case IllegalArgumentException _,
                IllegalStateException _,
                UnsupportedOperationException _,
                ClassCastException _,
                ArithmeticException _,
                DateTimeException _ -> bad("Câu Gremlin không chạy được: %s", readable(error));
        case NullPointerException _, IndexOutOfBoundsException _
        when insideTinkerPop(error) ->
            bad("Câu Gremlin không chạy được: có bước thiếu tham số hoặc nhận tham số null");
        default -> error;
    };
}
```

- **Dòng 201.** TinkerPop bọc lỗi của ta trong lỗi của nó. Lần theo chuỗi nguyên nhân để lấy lại câu gốc.
- **Dòng 207.** [`ExecutionBudget.timeout`](../execution/hop-dong.md#executionbudgettimeout): Lỗi báo khi câu bị ngắt giữa chừng, thường là vì chạy quá lâu.
- **Dòng 208.** [`GremlinEngine.readable`](#gremlinenginereadable): Lỗi của TinkerPop hay kèm tên lớp Java dài, người viết câu không cần thấy.
- **Dòng 222.** `when insideTinkerPop(error)`: `when` thêm điều kiện cho một nhánh `case`. Lỗi null trong thư viện là do câu viết sai, còn trong mã của mình là lỗi thật phải sửa.

### `GremlinEngine.insideTinkerPop`

TinkerPop không kiểm tra hết tham số của người dùng. Lỗi loại này mà nằm trong mã của mình thì vẫn phải lộ ra để sửa.

*Ai gọi: [`GremlinEngine.explain`](#gremlinengineexplain).*

```java 232
private static boolean insideTinkerPop(RuntimeException error) {
    return Arrays.stream(error.getStackTrace())
            .map(StackTraceElement::getClassName)
            .filter(name -> !name.startsWith("java.") && !name.startsWith("jdk."))
            .findFirst()
            .filter(name -> name.startsWith("org.apache.tinkerpop."))
            .isPresent();
}
```

- **Dòng 233.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.
- **Dòng 234.** `map` của `Stream`: đổi từng phần tử thành thứ khác. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 235.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 236.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.
- **Dòng 237.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 238.** `isPresent` của `Optional`: có giá trị không.

### `GremlinEngine.readable`

Lỗi của TinkerPop hay kèm tên lớp Java dài, người viết câu không cần thấy.

*Ai gọi: [`GremlinEngine.explain`](#gremlinengineexplain).*

```java 242
private static String readable(RuntimeException error) {
    String message =
            CAST.matcher(String.valueOf(error.getMessage())).replaceFirst("có bước cần $2 nhưng nhận được $1");
    return CLASS_NAME.matcher(message).replaceAll("$1");
}
```

- **Dòng 244.** `replaceFirst("có bước cần $2 nhưng nhận được $1")`: `$1`, `$2` là hai phần được bắt trong ngoặc của biểu thức. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

### `GremlinEngine.wrong`

*Ai gọi: [`GremlinEngine.explain`](#gremlinengineexplain).*

```java 248
private static DomainException wrong(String message) {
    Matcher position = POSITION.matcher(message);
    if (!position.find()) {
        return bad("Câu Gremlin viết sai: %s", message);
    }
    return bad(
            "Câu Gremlin sai ở dòng %s, ký tự %d: %s",
            position.group(1), Integer.parseInt(position.group(2)) + 1, syntax(position.group(3)));
}
```

- **Dòng 250.** `find` của `Matcher`: tìm chỗ khớp kế tiếp.
- **Dòng 255.** `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu. [`GremlinEngine.syntax`](#gremlinenginesyntax): Lời của bộ phân tích cú pháp là tiếng Anh, chỉ giữ lại chỗ mà nó không hiểu.

### `GremlinEngine.syntax`

Lời của bộ phân tích cú pháp là tiếng Anh, chỉ giữ lại chỗ mà nó không hiểu.

*Ai gọi: [`GremlinEngine.wrong`](#gremlinenginewrong).*

```java 259
private static String syntax(String message) {
    Matcher part = SYNTAX.matcher(message.strip());
    if (!part.find()) {
        return message;
    }
    String found = part.group(1);
    Matcher last = LAST_WORD.matcher(found);
    return last.find()
            ? "không hiểu chỗ '" + last.group() + "'"
            : "câu viết chưa xong ở đây, hãy xem lại dấu ngoặc và dấu phẩy";
}
```

- **Dòng 260.** `strip` của `String`: bỏ dấu cách ở hai đầu.

## `GremlinFeatures.java`

*Record, 57 dòng, `query/gremlin/GremlinFeatures.java`.*

Nói cho TinkerPop biết đồ thị này làm được gì.

TinkerPop hỏi "đồ thị này có hỗ trợ giao dịch không, có cho giá trị null không". Trả lời thật để nó báo lỗi sớm và rõ.

**Mượn từ thư viện**

- Ngôn ngữ Gremlin (TinkerPop): `Features` (đồ thị này làm được những gì), `Cardinality` (thuộc tính giữ một hay nhiều giá trị).

### Khai báo

```java 7
record GremlinFeatures(GremlinGraph owner) implements Features {
```

- **Dòng 7.** `implements`: `Features` (đồ thị này làm được những gì).

### `GremlinFeatures.graph`

*Ai gọi: thư viện, qua `Features.graph`.*

```java 8
@Override
public GraphFeatures graph() {
    return new GraphFeatures() {
        @Override
        public boolean supportsComputer() {
            return false;
        }

        @Override
        public boolean supportsTransactions() {
            return false;
        }

        @Override
        public boolean supportsThreadedTransactions() {
            return false;
        }
    };
}
```

- **Dòng 8.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GremlinFeatures.vertex`

TinkerPop hỏi "đồ thị này làm được những gì" trước khi chạy. Trả lời đúng thì câu không làm được sẽ báo lỗi sớm và rõ.

*Ai gọi: thư viện, qua `Features.vertex`.*

```java 28
@Override
public VertexFeatures vertex() {
    return new VertexFeatures() {
        @Override
        public Cardinality getCardinality(String key) {
            return owner.cardinality(key);
        }

        @Override
        public boolean supportsMetaProperties() {
            return false;
        }

        @Override
        public boolean supportsNullPropertyValues() {
            return false;
        }
    };
}
```

- **Dòng 33.** `return owner.cardinality(key);`: Một giá trị hay nhiều giá trị: theo schema, không theo mặc định của Gremlin.
- **Dòng 37.** `public boolean supportsMetaProperties() {`: Thuộc tính của thuộc tính. Không có.

### `GremlinFeatures.edge`

*Ai gọi: thư viện, qua `Features.edge`.*

```java 48
@Override
public EdgeFeatures edge() {
    return new EdgeFeatures() {
        @Override
        public boolean supportsNullPropertyValues() {
            return false;
        }
    };
}
```

## `GremlinGraph.java`

*Lớp, 245 dòng, `query/gremlin/GremlinGraph.java`.*

Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter). TinkerPop lo phần đọc câu và chạy từng bước, còn mọi lần đọc và ghi đều đi qua `LimitedGraphSession`. Mỗi lần chạy câu tạo một đối tượng mới.

Mẫu *Adapter*. TinkerPop định nghĩa một bộ giao diện `Graph`, `Vertex`, `Edge`. Ta cài đặt chúng, bên trong gọi sang [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). TinkerPop tưởng đang làm việc với một đồ thị của nó.

Vì hai bên đều có lớp tên `Vertex` nên trong thư mục này có chỗ phải viết đủ `vn.graphplatform.graphdata.model.Vertex`.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `OffsetDateTime` (ngày giờ kèm độ lệch múi giờ), `ZoneId` (tên múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Cấu hình của TinkerPop: `BaseConfiguration` (một bộ cấu hình trống).
- Ngôn ngữ Gremlin (TinkerPop): `GraphComputer` (chạy Gremlin trên toàn đồ thị, dự án không hỗ trợ), `TraversalStrategies` (các cách viết lại câu cho nhanh), `Edge` (cạnh), `Graph` (cả đồ thị, nhìn từ phía Gremlin), `Transaction` (giao dịch, nhìn từ phía Gremlin), `Vertex` (đỉnh), `Cardinality` (thuộc tính giữ một hay nhiều giá trị), `ServiceRegistry` (danh sách các việc đó), `CloseableIterator` (lấy từng phần tử, xong phải đóng), `ElementHelper` (tiện ích cho đỉnh và cạnh).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Element`](../graphdata/kieu.md#elementjava), [`IfExists`](../graphdata/kieu.md#ifexistsjava), [`Search`](../graphdata/kieu.md#searchjava).

### Khai báo

```java 41
public final class GremlinGraph implements Graph {
    static {
        TraversalStrategies strategies = TraversalStrategies.GlobalCache.getStrategies(Graph.class)
                .clone()
                .addStrategies(SearchStrategy.INSTANCE);
        // Không cho câu truy vấn gọi tên strategy này, nếu không withoutStrategies() sẽ tắt được phần kiểm tra trong
        // đó.
        TraversalStrategies.GlobalCache.denyStrategy(SearchStrategy.class);
        TraversalStrategies.GlobalCache.registerStrategies(GremlinGraph.class, strategies);
    }

    final LimitedGraphSession data;
    /** Những đỉnh và cạnh câu này vừa thêm, kèm thứ tự thêm. */
    private final Map<Object, Integer> added = new LinkedHashMap<>();

    GremlinGraph(LimitedGraphSession data) {
        this.data = data;
    }
```

- **Dòng 41.** `implements`: `Graph` (cả đồ thị, nhìn từ phía Gremlin).
- **Dòng 45.** `.addStrategies(SearchStrategy.INSTANCE);`: *Strategy* của TinkerPop là chỗ được sửa câu trước khi chạy. Xem [`SearchStrategy`](#searchstrategyjava).
- **Dòng 48.** Người dùng viết được `withoutStrategies(…)` trong câu. Không chặn thì họ tắt mất phần kiểm tra an toàn.
- **Dòng 52.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.

### `GremlinGraph.getServiceRegistry`

*Ai gọi: thư viện, qua `Graph.getServiceRegistry`.*

```java 60
@Override
public ServiceRegistry getServiceRegistry() {
    ServiceRegistry services = new ServiceRegistry();
    services.registerService(new SearchService(this));
    return services;
}
```

- **Dòng 60.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GremlinGraph.searchVertices`

Tìm đỉnh, đọc tới đâu lấy tới đó.

*Ai gọi: [`GremlinGraph.vertices`](#gremlingraphvertices), [`SearchService.execute`](#searchserviceexecute), [`SearchStep.find`](#searchstepfind).*

```java 68
Iterator<Vertex> searchVertices(Search search, Predicate<? super Vertex> matches) {
    return iterate(steady(data.vertices(search))
            .<Vertex>map(vertex -> new GremlinVertex(this, vertex))
            .filter(matches));
}
```

- **Dòng 69.** [`GremlinGraph.steady`](#gremlingraphsteady): Khi câu vừa quét vừa ghi thì chính những gì nó ghi có thể lọt vào chỗ sắp quét tới, và câu chạy mãi không hết.

### `GremlinGraph.searchEdges`

*Ai gọi: [`GremlinGraph.edges`](#gremlingraphedges), [`SearchStep.find`](#searchstepfind).*

```java 74
Iterator<Edge> searchEdges(Search search, Predicate<? super Edge> matches) {
    return iterate(steady(data.edges(search))
            .<Edge>map(edge -> new GremlinEdge(this, edge))
            .filter(matches));
}
```

### `GremlinGraph.vertices`

*Ai gọi: [`SearchStep.find`](#searchstepfind).*

```java 80
@Override
public Iterator<Vertex> vertices(Object... ids) {
    if (ids.length == 0) {
        return searchVertices(Search.all(), any -> true);
    }
    return Arrays.stream(ids)
            .map(id -> id instanceof Vertex vertex ? vertex.id() : id)
            .flatMap(id -> data.find(id).stream())
            .<Vertex>map(vertex -> new GremlinVertex(this, vertex))
            .toList()
            .iterator();
}
```

- **Dòng 83.** [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices): Tìm đỉnh, đọc tới đâu lấy tới đó.
- **Dòng 87.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`LimitedGraphSession.find`](../execution/hop-dong.md#limitedgraphsessionfind): Tìm theo ID người dùng viết trong câu.
- **Dòng 89.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `GremlinGraph.edges`

*Ai gọi: [`SearchStep.find`](#searchstepfind).*

```java 93
@Override
public Iterator<Edge> edges(Object... ids) {
    if (ids.length == 0) {
        return searchEdges(Search.all(), any -> true);
    }
    return Arrays.stream(ids)
            .map(id -> id instanceof Edge edge ? edge.id() : id)
            .map(id -> data.edge(EdgeId.parse(id.toString(), data.schema())))
            .filter(Objects::nonNull)
            .<Edge>map(edge -> new GremlinEdge(this, edge))
            .toList()
            .iterator();
}
```

- **Dòng 100.** [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse): Đọc lại chuỗi do `toString` viết ra.
- **Dòng 101.** `nonNull` của `Objects`: khác null.

### `GremlinGraph.addVertex`

*Ai gọi: thư viện, qua `Graph.addVertex`.*

```java 107
@Override
public Vertex addVertex(Object... keyValues) {
    ElementHelper.legalPropertyKeyValueArray(keyValues);
    String label = ElementHelper.getLabelValue(keyValues)
            .orElseThrow(() -> new IllegalArgumentException("Thêm đỉnh phải nói rõ loại, ví dụ addV('người')"));
    Object id = ElementHelper.getIdValue(keyValues).orElse(null);
    vn.graphplatform.graphdata.model.Vertex vertex =
            data.editor().addVertex(label, id, properties(keyValues), IfExists.FAIL);
    added.put(vertex.id(), added.size());
    return new GremlinVertex(this, vertex);
}
```

- **Dòng 109.** `ElementHelper.legalPropertyKeyValueArray(keyValues);`: Tham số là dãy tên, giá trị, tên, giá trị… Hàm có sẵn của thư viện kiểm số phần tử chẵn.
- **Dòng 111.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.
- **Dòng 112.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.
- **Dòng 114.** `IfExists.FAIL`: Gremlin `addV` nghĩa là thêm mới, nên trùng là lỗi, không ghi đè.

### `GremlinGraph.addEdge`

*Ai gọi: [`GremlinVertex.addEdge`](#gremlinvertexaddedge).*

```java 119
Edge addEdge(String label, Object source, Object target, Object... keyValues) {
    ElementHelper.legalPropertyKeyValueArray(keyValues);
    vn.graphplatform.graphdata.model.Edge edge =
            data.editor().addEdge(label, source, target, properties(keyValues), IfExists.FAIL);
    added.put(edge.id(), added.size());
    return new GremlinEdge(this, edge);
}
```

### `GremlinGraph.properties`

Thuộc tính nhiều giá trị có thể được viết thành nhiều lần property() cùng tên.

Gremlin đưa thuộc tính thành một mảng xen kẽ: `["tên", "An", "tuổi", 30]`.

*Ai gọi: [`GremlinGraph.addVertex`](#gremlingraphaddvertex), [`GremlinGraph.addEdge`](#gremlingraphaddedge).*

```java 128
private Map<String, Object> properties(Object[] keyValues) {
    Map<String, Object> properties = new LinkedHashMap<>();
    for (int i = 0; i < keyValues.length; i += 2) {
        if (!(keyValues[i] instanceof String key)) {
            continue;
        }
        Object value = stored(keyValues[i + 1]);
        boolean more = properties.containsKey(key) && cardinality(key) != Cardinality.single;
        properties.put(key, more ? joined(properties.get(key), value) : value);
    }
    return properties;
}
```

- **Dòng 130.** `i += 2`: Mỗi bước nhảy qua một cặp.
- **Dòng 131.** `if (!(keyValues[i] instanceof String key)) {`: Khóa không phải chữ là `T.id` hoặc `T.label`, được xử lý ở nơi khác.
- **Dòng 135.** `boolean more = properties.containsKey(key)`: Cùng một tên xuất hiện hai lần mà thuộc tính nhận nhiều giá trị thì gom lại thành danh sách.

### `GremlinGraph.joined`

*Ai gọi: [`GremlinGraph.properties`](#gremlingraphproperties), [`GremlinVertex.property`](#gremlinvertexproperty).*

```java 141
static List<Object> joined(Object first, Object second) {
    List<Object> all = new ArrayList<>(first instanceof Collection<?> items ? items : List.of(first));
    if (second instanceof Collection<?> items) {
        all.addAll(items);
    } else {
        all.add(second);
    }
    return all;
}
```

### `GremlinGraph.cardinality`

*Ai gọi: [`GremlinFeatures.vertex`](#gremlinfeaturesvertex), [`GremlinGraph.properties`](#gremlingraphproperties), [`GremlinVertex.property`](#gremlinvertexproperty).*

```java 151
Cardinality cardinality(String key) {
    return switch (data.schema().property(key).cardinality()) {
        case SINGLE -> Cardinality.single;
        case LIST -> Cardinality.list;
        case SET -> Cardinality.set;
    };
}
```

### `GremlinGraph.shown`

TinkerPop tính toán ngày giờ bằng OffsetDateTime.

*Ai gọi: [`GremlinEdge.properties`](#gremlinedgeproperties), [`GremlinVertex.properties`](#gremlinvertexproperties), [`SearchStrategy.fit`](#searchstrategyfit-2).*

```java 160
static Object shown(Object value) {
    return value instanceof LocalDateTime time
            ? time.atZone(ZoneId.systemDefault()).toOffsetDateTime()
            : value;
}
```

- **Dòng 162.** `time.atZone(ZoneId.systemDefault()).toOffsetDateTime()`: Kho cất giờ không kèm múi giờ, TinkerPop đòi có múi giờ. Đổi lúc vào và lúc ra.

### `GremlinGraph.stored`

*Ai gọi: [`GremlinEdge.property`](#gremlinedgeproperty), [`GremlinGraph.properties`](#gremlingraphproperties), [`GremlinProperties.OfVertex.remove`](#gremlinpropertiesofvertexremove), [`GremlinResults.plain`](#gremlinresultsplain), [`GremlinVertex.property`](#gremlinvertexproperty), [`SearchStep.condition`](#searchstepcondition) và 1 chỗ khác.*

```java 166
static Object stored(Object value) {
    return switch (value) {
        case OffsetDateTime time ->
            time.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        case Collection<?> items -> items.stream().map(GremlinGraph::stored).toList();
        case null, default -> value;
    };
}
```

- **Dòng 170.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

### `GremlinGraph.steady`

Khi câu vừa quét vừa ghi thì chính những gì nó ghi có thể lọt vào chỗ sắp quét tới, và câu chạy mãi không hết. Vì vậy mỗi lần quét bỏ qua thứ được thêm sau khi nó bắt đầu, và không trả một thứ hai lần.

Câu `g.V().addV('nguoi')` nghĩa là "với mỗi đỉnh, thêm một đỉnh". Quét tới đâu thêm tới đó thì gặp lại chính những đỉnh vừa thêm, và không bao giờ hết.

*Ai gọi: [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices), [`GremlinGraph.searchEdges`](#gremlingraphsearchedges).*

```java 179
private <E extends Element> Stream<E> steady(Stream<E> found) {
    if (!data.writing()) {
        return found;
    }
    int start = added.size();
    Set<Object> seen = new HashSet<>();
    return found.filter(element -> added.getOrDefault(element.id(), -1) < start && seen.add(element.id()));
}
```

- **Dòng 185.** `added.getOrDefault(element.id(), -1) < start`: Chỉ nhận đỉnh có từ trước lúc bắt đầu quét. `seen.add(element.id())`: `add` trả về false nếu đã có. Một câu làm hai việc: nhớ và kiểm trùng. `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.

### `GremlinGraph.iterate`

*Ai gọi: [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices), [`GremlinGraph.searchEdges`](#gremlingraphsearchedges), [`GremlinVertex.edges`](#gremlinvertexedges), [`GremlinVertex.vertices`](#gremlinvertexvertices).*

```java 188
static <E> CloseableIterator<E> iterate(Stream<E> stream) {
    Iterator<E> items = stream.iterator();
    return new CloseableIterator<>() {
        @Override
        public boolean hasNext() {
            return items.hasNext();
        }

        @Override
        public E next() {
            return items.next();
        }

        @Override
        public void close() {
            stream.close();
        }
    };
}
```

- **Dòng 203.** `stream.close();`: Lý do phải có hàm này: `Stream` đang giữ một lần quét RocksDB. `Iterator` thường của Java không đóng được, nên phải bọc thành loại đóng được.

### `GremlinGraph.features`

*Ai gọi: thư viện, qua `Graph.features`.*

```java 208
@Override
public Features features() {
    return new GremlinFeatures(this);
}
```

### `GremlinGraph.compute`

Các hàm TinkerPop đòi phải có nhưng ta không hỗ trợ thì ném đúng ngoại lệ mà thư viện quy định.

*Ai gọi: thư viện, qua `Graph.compute`.*

```java 213
@Override
public <C extends GraphComputer> C compute(Class<C> type) {
    throw Exceptions.graphComputerNotSupported();
}
```

### `GremlinGraph.compute (2)`

*Ai gọi: thư viện, qua `Graph.compute`.*

```java 218
@Override
public GraphComputer compute() {
    throw Exceptions.graphComputerNotSupported();
}
```

### `GremlinGraph.tx`

*Ai gọi: thư viện, qua `Graph.tx`.*

```java 223
@Override
public Transaction tx() {
    throw Exceptions.transactionsNotSupported();
}
```

### `GremlinGraph.variables`

*Ai gọi: thư viện, qua `Graph.variables`.*

```java 228
@Override
public Variables variables() {
    throw Exceptions.variablesNotSupported();
}
```

### `GremlinGraph.configuration`

*Ai gọi: thư viện, qua `Graph.configuration`.*

```java 233
@Override
public Configuration configuration() {
    return new BaseConfiguration();
}
```

### `GremlinGraph.close`

*Ai gọi: thư viện, qua `Graph.close`.*

```java 238
@Override
public void close() {}
```

### `GremlinGraph.toString`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 241
@Override
public String toString() {
    return "graph";
}
```

## `GremlinProfile.java`

*Lớp, 107 dòng, `query/gremlin/GremlinProfile.java`.*

Đổi số đo của bước `profile()` thành cùng một dạng với PROFILE của Cypher, để người dùng chỉ phải học một cách đọc. TinkerPop in nó thành một bảng bằng chữ, chỉ thẳng hàng trên màn hình dòng lệnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian).
- Ngôn ngữ Gremlin (TinkerPop): `Metrics` (số đo của một bước), `TraversalMetrics` (số đo của cả câu).

**Dùng của dự án:** [`QueryPlan`](hop-dong.md#queryplanjava).

### Khai báo

```java 16
final class GremlinProfile {
    /** Bước nào làm gì, tìm theo đoạn có trong tên bước. Đoạn dài phải đứng trước đoạn ngắn nằm trong nó. */
    private static final Map<String, String> MEANINGS = new LinkedHashMap<>();

    static {
        MEANINGS.put("LabelCount", "Lấy số đếm có sẵn");
        MEANINGS.put("GraphStep", "Tìm đỉnh hoặc cạnh để bắt đầu");
        MEANINGS.put("SearchStep", "Tìm đỉnh hoặc cạnh để bắt đầu");
        MEANINGS.put("AddVertex", "Thêm đỉnh");
        MEANINGS.put("AddEdge", "Thêm cạnh");
        MEANINGS.put("Merge", "Thêm nếu chưa có");
        MEANINGS.put("AddProperty", "Ghi thuộc tính");
        MEANINGS.put("Drop", "Xóa");
        MEANINGS.put("EdgeVertex", "Lấy đỉnh ở đầu cạnh");
        MEANINGS.put("EdgeOtherVertex", "Lấy đỉnh ở đầu cạnh");
        MEANINGS.put("VertexStep", "Đi theo cạnh");
        MEANINGS.put("ShortestPath", "Tìm đường ngắn nhất");
        MEANINGS.put("Repeat", "Lặp lại");
        MEANINGS.put("GroupCount", "Đếm theo nhóm");
        MEANINGS.put("Group", "Gom nhóm");
        MEANINGS.put("Count", "Đếm");
        MEANINGS.put("Sum", "Cộng lại");
        MEANINGS.put("Mean", "Tính trung bình");
        MEANINGS.put("Max", "Lấy lớn nhất");
        MEANINGS.put("Min", "Lấy nhỏ nhất");
        MEANINGS.put("Order", "Sắp xếp");
        MEANINGS.put("Dedup", "Bỏ trùng");
        MEANINGS.put("Range", "Lấy một phần");
        MEANINGS.put("Tail", "Lấy một phần");
        MEANINGS.put("Sample", "Lấy ngẫu nhiên");
        MEANINGS.put("Barrier", "Gom lại để làm một lượt");
        MEANINGS.put("Aggregate", "Gom lại để dùng sau");
        MEANINGS.put("SimplePath", "Bỏ đường đi vòng lại");
        MEANINGS.put("PathFilter", "Lọc theo đường đi");
        MEANINGS.put("Path", "Ghi lại đường đi");
        MEANINGS.put("Match", "Khớp mẫu");
        MEANINGS.put("Union", "Rẽ nhánh");
        MEANINGS.put("Coalesce", "Rẽ nhánh");
        MEANINGS.put("Choose", "Rẽ nhánh");
        MEANINGS.put("Optional", "Rẽ nhánh");
        MEANINGS.put("Branch", "Rẽ nhánh");
        MEANINGS.put("Propert", "Lấy thuộc tính");
        MEANINGS.put("ElementMap", "Lấy thuộc tính");
        MEANINGS.put("Project", "Chọn giá trị");
        MEANINGS.put("Select", "Chọn giá trị");
        MEANINGS.put("IdStep", "Lấy ID");
        MEANINGS.put("LabelStep", "Lấy tên loại");
        MEANINGS.put("Has", "Lọc");
        MEANINGS.put("Where", "Lọc");
        MEANINGS.put("Filter", "Lọc");
        MEANINGS.put("IsStep", "Lọc");
        MEANINGS.put("NotStep", "Lọc");
        MEANINGS.put("AndStep", "Lọc");
        MEANINGS.put("OrStep", "Lọc");
    }

    private GremlinProfile() {}
```

- **Dòng 18.** `LinkedHashMap` giữ đúng thứ tự thêm vào. Ở đây thứ tự quan trọng: tìm từ trên xuống, gặp cái đầu tiên khớp thì dừng.
- **Dòng 20.** `static {`: Khối chạy một lần khi lớp được nạp.
- **Dòng 34.** `MEANINGS.put("GroupCount", "Đếm theo nhóm");`: Phải đứng trước `Group` và `Count`, vì tên này chứa cả hai chữ đó.
- **Dòng 57.** `MEANINGS.put("Propert", "Lấy thuộc tính");`: Cụt đuôi có chủ ý, để khớp cả `Property` lẫn `Properties`.

### `GremlinProfile.of`

*Ai gọi: [`GremlinEngine.send`](#gremlinenginesend-2).*

```java 74
static QueryPlan of(TraversalMetrics metrics) {
    return new QueryPlan(true, steps(metrics.getMetrics()), List.of());
}
```

### `GremlinProfile.steps`

*Ai gọi: [`GremlinProfile.of`](#gremlinprofileof), [`GremlinProfile.step`](#gremlinprofilestep).*

```java 78
private static List<QueryPlan.Step> steps(Collection<? extends Metrics> metrics) {
    return metrics.stream().map(GremlinProfile::step).toList();
}
```

### `GremlinProfile.step`

*Ai gọi: [`GremlinProfile.steps`](#gremlinprofilesteps).*

```java 82
private static QueryPlan.Step step(Metrics metrics) {
    // Tên có dạng VertexStep(OUT,[quen],vertex): trước ngoặc là bước, trong ngoặc là cách làm.
    String text = metrics.getName();
    int bracket = text.indexOf('(');
    String operator = bracket < 0 ? text : text.substring(0, bracket);
    String detail = bracket < 0 ? "" : text.substring(bracket + 1, Math.max(bracket + 1, text.lastIndexOf(')')));
    Long rows = metrics.getCount(TraversalMetrics.ELEMENT_COUNT_ID);
    return new QueryPlan.Step(
            operator,
            meaning(operator),
            detail,
            null,
            rows == null ? 0 : rows,
            null,
            metrics.getDuration(TimeUnit.MICROSECONDS),
            steps(metrics.getNested()));
}
```

- **Dòng 87.** `max` của `Math`: lấy số lớn hơn.

### `GremlinProfile.meaning`

*Ai gọi: [`GremlinProfile.step`](#gremlinprofilestep).*

```java 100
private static String meaning(String operator) {
    return MEANINGS.entrySet().stream()
            .filter(entry -> operator.contains(entry.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(operator);
}
```

- **Dòng 101.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.
- **Dòng 102.** `operator.contains(entry.getKey())`: Tìm theo một đoạn của tên. Vì vậy thứ tự trong bảng quan trọng: `GroupCount` phải đứng trước `Group` và `Count`.

## `GremlinProperties.java`

*Lớp, 98 dòng, `query/gremlin/GremlinProperties.java`.*

Thuộc tính theo cách nhìn của TinkerPop.

TinkerPop coi thuộc tính là một đối tượng riêng có thể xóa. Hai `record` này đóng vai đó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự).
- Ngôn ngữ Gremlin (TinkerPop): `Property` (một thuộc tính), `Vertex` (đỉnh), `VertexProperty` (thuộc tính của đỉnh), `ElementHelper` (tiện ích cho đỉnh và cạnh).

### Khai báo

```java 14
final class GremlinProperties {
    private GremlinProperties() {}
```

### `GremlinProperties.wanted`

Có đọc thuộc tính này không; không nêu tên nào thì đọc hết. Kết quả thuật toán có tên bắt đầu bằng ~ cũng đọc được.

*Ai gọi: [`GremlinEdge.properties`](#gremlinedgeproperties), [`GremlinVertex.properties`](#gremlinvertexproperties).*

```java 21
static boolean wanted(String key, String... keys) {
    return keys == null || keys.length == 0 || Arrays.asList(keys).contains(key);
}
```

### `GremlinProperties.OfEdge`

```java 25
record OfEdge<V>(GremlinEdge element, String key, V value) implements Property<V> {
```

- **Dòng 25.** `implements`: `Property<V>` (một thuộc tính).

### `GremlinProperties.OfEdge.isPresent`

*Ai gọi: thư viện, qua `Property.isPresent`.*

```java 26
@Override
public boolean isPresent() {
    return true;
}
```

- **Dòng 26.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GremlinProperties.OfEdge.remove`

*Ai gọi: thư viện, qua `Property.remove`.*

```java 31
@Override
public void remove() {
    element.property(key, null);
}
```

### `GremlinProperties.OfEdge.equals`

*Ai gọi: thư viện, qua `Record.equals`.*

```java 36
@Override
public boolean equals(Object other) {
    return ElementHelper.areEqual(this, other);
}
```

### `GremlinProperties.OfEdge.hashCode`

*Ai gọi: thư viện, qua `Record.hashCode`.*

```java 41
@Override
public int hashCode() {
    return ElementHelper.hashCode(this);
}
```

### `GremlinProperties.OfVertex`

- `index`: vị trí trong danh sách, nếu thuộc tính có nhiều giá trị

```java 48
record OfVertex<V>(GremlinVertex owner, String key, V value, int index) implements VertexProperty<V> {
```

- **Dòng 48.** `implements`: `VertexProperty<V>` (thuộc tính của đỉnh).

### `GremlinProperties.OfVertex.element`

*Ai gọi: thư viện, qua `VertexProperty.element`.*

```java 49
@Override
public Vertex element() {
    return owner;
}
```

### `GremlinProperties.OfVertex.id`

*Ai gọi: [`GremlinGraph.vertices`](#gremlingraphvertices), [`GremlinGraph.edges`](#gremlingraphedges), [`GremlinVertex.addEdge`](#gremlinvertexaddedge). Kiểm thử gọi thẳng: `GremlinTest`.*

```java 54
@Override
public Object id() {
    return owner.id() + ">" + key + ">" + index;
}
```

### `GremlinProperties.OfVertex.isPresent`

*Ai gọi: thư viện, qua `Property.isPresent`.*

```java 59
@Override
public boolean isPresent() {
    return true;
}
```

### `GremlinProperties.OfVertex.remove`

*Ai gọi: thư viện, qua `Property.remove`.*

```java 64
@Override
public void remove() {
    Object now = owner.data().properties().get(key);
    Object left = null;
    if (now instanceof List<?> items) {
        List<Object> others = new ArrayList<>(items);
        others.remove(GremlinGraph.stored(value));
        if (!others.isEmpty()) {
            left = others;
        }
    }
    ((GremlinGraph) owner.graph()).data.editor().updateVertex(owner.id(), Collections.singletonMap(key, left));
}
```

- **Dòng 70.** `others.remove(GremlinGraph.stored(value));`: Thuộc tính là danh sách thì chỉ bỏ một phần tử. Hết phần tử mới bỏ cả thuộc tính.
- **Dòng 75.** [`GraphWriteSession.updateVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Sửa những thuộc tính có trong `changes`, giá trị null là bỏ thuộc tính đó. [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor): Để ghi.

### `GremlinProperties.OfVertex.property`

*Ai gọi: thư viện, qua `Element.property`.*

```java 78
@Override
public <U> Property<U> property(String key, U value) {
    throw VertexProperty.Exceptions.metaPropertiesNotSupported();
}
```

### `GremlinProperties.OfVertex.properties`

*Ai gọi: thư viện, qua `VertexProperty.properties`.*

```java 83
@Override
public <U> Iterator<Property<U>> properties(String... keys) {
    return Collections.emptyIterator();
}
```

### `GremlinProperties.OfVertex.equals`

*Ai gọi: thư viện, qua `Record.equals`.*

```java 88
@Override
public boolean equals(Object other) {
    return ElementHelper.areEqual(this, other);
}
```

### `GremlinProperties.OfVertex.hashCode`

*Ai gọi: thư viện, qua `Record.hashCode`.*

```java 93
@Override
public int hashCode() {
    return ElementHelper.hashCode((org.apache.tinkerpop.gremlin.structure.Element) this);
}
```

## `GremlinResults.java`

*Lớp, 89 dòng, `query/gremlin/GremlinResults.java`.*

Đổi kết quả của TinkerPop thành những kiểu mà miền query trình bày được.

**Mượn từ thư viện**

- Ngày giờ: `OffsetDateTime` (ngày giờ kèm độ lệch múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Ngôn ngữ Gremlin (TinkerPop): `Path` (đường đã đi qua), `TraversalExplanation` (lời giải thích cách chạy), `Property` (một thuộc tính), `T` (các tên đặc biệt: mã, loại).

**Dùng của dự án:** [`ExecutionBudget`](../execution/hop-dong.md#executionbudgetjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 20
final class GremlinResults {
    private static final int LARGEST = 1_000_000;

    private final ExecutionBudget executionBudget;
    private int values;

    GremlinResults(ExecutionBudget executionBudget) {
        this.executionBudget = executionBudget;
    }
```

- **Dòng 23.** `executionBudget`: [`ExecutionBudget`](../execution/hop-dong.md#executionbudgetjava). Phần thời gian và số lần đọc mà một câu còn được dùng.

### `GremlinResults.plain`

*Ai gọi: [`GremlinEngine.send`](#gremlinenginesend-2), [`GremlinResults.plain`](#gremlinresultsplain-2), [`GremlinResults.plain`](#gremlinresultsplain-3), [`GremlinResults.name`](#gremlinresultsname).*

```java 30
Object plain(Object value) {
    check(++values <= LARGEST, "Kết quả có hơn %d giá trị, hãy thu hẹp câu hỏi", LARGEST);
    executionBudget.step();
    return switch (value) {
        case null -> null;
        case GremlinVertex vertex -> vertex.data();
        case GremlinEdge edge -> edge.data();
        case Path path -> new vn.graphplatform.query.model.Path(plain(path.objects()), path.labels());
        case Property<?> property -> {
            Map<String, Object> pair = new LinkedHashMap<>();
            pair.put("key", property.key());
            pair.put("value", plain(property.value()));
            yield pair;
        }
        case Map<?, ?> map -> plain(map);
        case Map.Entry<?, ?> entry -> {
            Map<String, Object> single = new LinkedHashMap<>();
            single.put(name(entry.getKey()), plain(entry.getValue()));
            yield single;
        }
        case Collection<?> items -> plain(items);
        case TraversalExplanation _ -> value.toString().lines().toList();
        case OffsetDateTime _ -> GremlinGraph.stored(value);
        case String _, Number _, Boolean _, UUID _, byte[] _ -> value;
        default -> value.toString();
    };
}
```

- **Dòng 31.** `check(++values <= LARGEST,`: Đếm **mọi** giá trị, kể cả nằm sâu trong danh sách.
- **Dòng 32.** [`ExecutionBudget.step`](../execution/hop-dong.md#executionbudgetstep): Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.
- **Dòng 42.** `yield pair;`: Nhánh có nhiều dòng thì dùng `yield` để trả giá trị. `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 47.** [`GremlinResults.name`](#gremlinresultsname): Khóa của Map trong JSON phải là chữ, còn trong Gremlin có thể là cả một đỉnh.
- **Dòng 51.** `lines` của `String`: đi qua từng dòng chữ.

### `GremlinResults.plain (2)`

*Ai gọi: [`GremlinResults.plain`](#gremlinresultsplain).*

```java 58
private List<Object> plain(Collection<?> items) {
    List<Object> list = new ArrayList<>();
    // Không dùng stream(): BulkSet của TinkerPop chỉ lặp lại đủ số lần khi duyệt bằng iterator.
    for (Object item : items) {
        list.add(plain(item));
    }
    return list;
}
```

- **Dòng 61.** `for (Object item : items) {`: `BulkSet` của TinkerPop cất "An × 3" thành một phần tử. Chỉ duyệt bằng `for` mới ra đủ ba lần.

### `GremlinResults.plain (3)`

*Ai gọi: [`GremlinResults.plain`](#gremlinresultsplain).*

```java 67
private Map<String, Object> plain(Map<?, ?> map) {
    Map<String, Object> named = new LinkedHashMap<>();
    map.forEach((key, value) -> {
        String name = name(key);
        // elementMap() có thể gặp thuộc tính tên id, trùng với khóa T.id.
        while (named.containsKey(name)) {
            name = "properties." + name;
        }
        named.put(name, plain(value));
    });
    return named;
}
```

- **Dòng 72.** `while (named.containsKey(name)) {`: Trùng tên thì thêm chữ ở trước, để không giá trị nào bị mất.

### `GremlinResults.name`

Khóa của Map trong JSON phải là chữ, còn trong Gremlin có thể là cả một đỉnh.

*Ai gọi: [`GremlinResults.plain`](#gremlinresultsplain), [`GremlinResults.plain`](#gremlinresultsplain-3).*

```java 81
private String name(Object key) {
    return switch (key) {
        case T token -> token.name();
        case GremlinVertex vertex -> String.valueOf(Values.show(vertex.id()));
        case GremlinEdge edge -> edge.id().toString();
        case null, default -> String.valueOf(plain(key));
    };
}
```

- **Dòng 84.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

## `GremlinSchemaCheck.java`

*Lớp, 246 dòng, `query/gremlin/GremlinSchemaCheck.java`.*

Đi dọc câu Gremlin do AI viết để tìm chỗ chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hỏi thuộc tính mà loại đó không có, dùng bước của đỉnh khi đang đứng ở cạnh. Người viết thì để yên; AI viết thì phải báo để viết lại, nếu không người hỏi sẽ tưởng là không có dữ liệu.

Các bước được nhận ra qua giao diện chung (…Contract), vì lúc mới dựng TinkerPop dùng bước tạm thay cho bước thật. Ở mỗi bước chỉ cần nhớ đang đứng ở những loại nào. Danh sách `null` nghĩa là không biết, khi đó không báo gì.

Bắt lỗi **ý nghĩa** của câu do AI viết. Câu đúng văn phạm nhưng hỏi ngược chiều cạnh thì ra kết quả rỗng, và người dùng sẽ hiểu lầm là không có dữ liệu.

Cách làm: đi từng bước, nhớ "đang đứng ở những loại nào".

```text
g.V()                  → mọi loại đỉnh
 .hasLabel('nguoi')    → [nguoi]
 .out('lam_viec_o')    → [cong_ty]
 .out('quen')          → báo lỗi: cạnh 'quen' đi từ 'nguoi'
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Ngôn ngữ Gremlin (TinkerPop): `Step` (một bước của câu), `Traversal` (cả câu, gồm nhiều bước), `ValueTraversal` (bước nhỏ chỉ lấy một thuộc tính), `TraversalParent` (bước chứa câu con), `FilterStep` (khung của bước lọc), `HasStep` (bước `has`), `OrStep` (bước `or`), `RangeGlobalStepContract` (bước `limit`, `range`), `TailGlobalStepContract` (bước `tail`), `EdgeOtherVertexStep` (từ cạnh sang đầu bên kia), `EdgeVertexStep` (từ cạnh sang đỉnh đầu hoặc cuối), `ElementMapStep` (bước `elementMap`), `GraphStepContract` (phần chung của bước đó), `GroupStep` (bước `group`), `NoOpBarrierStep` (gom các thứ giống nhau lại cho nhanh), `OrderGlobalStep` (bước `order`), `ProjectStep` (bước `project`), `PropertiesStep` (bước `values`, `properties`), `PropertyMapStep` (bước `valueMap`), `VertexStepContract` (bước `out`, `in`, `both`), `HasContainer` (một điều kiện lọc: tên và cách so), `Direction` (hướng ra, vào, cả hai).

**Dùng của dự án:** [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 46
final class GremlinSchemaCheck {
    private final Schema schema;

    private GremlinSchemaCheck(Schema schema) {
        this.schema = schema;
    }
```

- **Dòng 47.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `GremlinSchemaCheck.check`

*Ai gọi: [`GremlinEngine.fit`](#gremlinenginefit).*

```java 53
static void check(Schema schema, Traversal.Admin<?, ?> traversal) {
    new GremlinSchemaCheck(schema).walk(traversal, null);
}
```

### `GremlinSchemaCheck.walk`

*Ai gọi: [`GremlinSchemaCheck.check`](#gremlinschemacheckcheck), [`GremlinSchemaCheck.children`](#gremlinschemacheckchildren).*

```java 57
private void walk(Traversal.Admin<?, ?> traversal, List<? extends Label> start) {
    // by('tên') là một traversal không có bước nào.
    if (traversal instanceof ValueTraversal<?, ?> value) {
        properties(start, value.getPropertyKey());
    }
    List<? extends Label> here = start;
    for (Step<?, ?> step : traversal.getSteps()) {
        here = after(step, here);
    }
}
```

- **Dòng 60.** [`GremlinSchemaCheck.properties`](#gremlinschemacheckproperties): Hỏi thuộc tính mà không loại nào ở đây có thì chắc chắn không ra gì.
- **Dòng 64.** [`GremlinSchemaCheck.after`](#gremlinschemacheckafter): Các loại có thể đứng ở đó sau một bước.

### `GremlinSchemaCheck.after`

Các loại có thể đứng ở đó sau một bước.

*Ai gọi: [`GremlinSchemaCheck.walk`](#gremlinschemacheckwalk).*

```java 69
private List<? extends Label> after(Step<?, ?> step, List<? extends Label> here) {
    return switch (step) {
        case GraphStepContract<?, ?> all -> all.returnsVertex() ? schema.vertexLabels() : edges();
        case HasStep<?> has -> {
            List<? extends Label> left = here;
            for (HasContainer condition : has.getHasContainers()) {
                left = keep(condition, left);
            }
            yield left;
        }
        case VertexStepContract<?> move -> move(move, here);
        case EdgeVertexStep end -> ends(end.getDirection(), here);
        case EdgeOtherVertexStep _ -> ends(Direction.BOTH, here);
        case PropertiesStep<?> read -> properties(here, read.getPropertyKeys());
        case PropertyMapStep<?, ?> read -> properties(here, read.getPropertyKeys());
        case ElementMapStep<?, ?> read -> properties(here, read.getPropertyKeys());
        // Một nhánh của or() không ra gì thì nhánh khác vẫn có thể ra.
        case OrStep<?> _, NoOpBarrierStep<?> _, RangeGlobalStepContract<?> _, TailGlobalStepContract<?> _ -> here;
        case FilterStep<?> filter -> {
            if (filter instanceof TraversalParent parent) {
                children(parent, here);
            }
            yield here;
        }
        case OrderGlobalStep<?, ?> order -> {
            children(order, here);
            yield here;
        }
        case ProjectStep<?, ?> project -> children(project, here);
        case GroupStep<?, ?, ?> group -> children(group, here);
        default -> null;
    };
}
```

- **Dòng 71.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 86.** `case OrStep<?> _, NoOpBarrierStep<?> _,`: Các bước không làm đổi chỗ đang đứng.
- **Dòng 99.** `default -> null;`: Bước không hiểu thì trả về "không biết", và từ đó không báo gì nữa. Thà bỏ sót còn hơn báo oan.

### `GremlinSchemaCheck.children`

*Ai gọi: [`GremlinSchemaCheck.after`](#gremlinschemacheckafter).*

```java 103
private List<? extends Label> children(TraversalParent parent, List<? extends Label> here) {
    for (Traversal.Admin<?, ?> child : parent.getLocalChildren()) {
        walk(child, here);
    }
    return null;
}
```

### `GremlinSchemaCheck.keep`

*Ai gọi: [`GremlinSchemaCheck.after`](#gremlinschemacheckafter).*

```java 110
private List<? extends Label> keep(HasContainer condition, List<? extends Label> here) {
    if (SearchStrategy.isProperty(condition)) {
        properties(here, condition.getKey());
        return here == null
                ? null
                : here.stream()
                        .filter(label -> has(label, condition.getKey()))
                        .toList();
    }
    List<String> names = SearchStrategy.isLabel(condition) ? SearchStrategy.labels(condition) : List.of();
    if (names.isEmpty()) {
        return here;
    }
    List<String> real = names.stream()
            .flatMap(name -> SearchStrategy.family(name, schema))
            .toList();
    if (here == null) {
        return null;
    }
    List<? extends Label> left =
            here.stream().filter(label -> real.contains(label.name())).toList();
    if (left.isEmpty()) {
        throw bad("Chỗ hasLabel('%s') đang là %s nên không bao giờ khớp", names.getFirst(), named(here));
    }
    return left;
}
```

- **Dòng 111.** [`SearchStrategy.isProperty`](#searchstrategyisproperty): Điều kiện về một thuộc tính có khai báo, nên có thể tìm bằng chỉ mục.
- **Dòng 119.** [`SearchStrategy.labels`](#searchstrategylabels): Tên các loại mà điều kiện này chấp nhận, hoặc rỗng nếu nó không liệt kê ra.
- **Dòng 124.** [`SearchStrategy.family`](#searchstrategyfamily): Cạnh chỉ mang tên loại con, nên hỏi loại cha phải đổi ra tên các loại con.
- **Dòng 132.** `getFirst` của `List`: phần tử đầu.

### `GremlinSchemaCheck.properties`

Hỏi thuộc tính mà không loại nào ở đây có thì chắc chắn không ra gì. Sau bước này là giá trị, không còn là đỉnh hay cạnh.

*Ai gọi: [`GremlinSchemaCheck.walk`](#gremlinschemacheckwalk), [`GremlinSchemaCheck.after`](#gremlinschemacheckafter), [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep).*

```java 141
private List<? extends Label> properties(List<? extends Label> here, String... keys) {
    for (String key : keys) {
        if (key == null || AlgorithmResults.isResult(key)) {
            continue;
        }
        schema.property(key);
        if (here == null || here.isEmpty() || here.stream().anyMatch(label -> has(label, key))) {
            continue;
        }
        String owners = Stream.<Label>concat(schema.vertexLabels().stream(), edges().stream())
                .filter(label -> has(label, key))
                .map(label -> kind(label) + " '" + label.name() + "'")
                .collect(Collectors.joining(", "));
        throw bad(
                "%s không có thuộc tính '%s'%s",
                named(here), key, owners.isEmpty() ? "" : ". Thuộc tính này nằm ở " + owners);
    }
    return null;
}
```

- **Dòng 143.** [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 147.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 150.** `concat` của `Stream`: nối hai dòng phần tử.
- **Dòng 153.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `GremlinSchemaCheck.move`

*Ai gọi: [`GremlinSchemaCheck.after`](#gremlinschemacheckafter).*

```java 161
private List<? extends Label> move(VertexStepContract<?> step, List<? extends Label> here) {
    List<EdgeLabel> named = Stream.of(step.getEdgeLabels())
            .map(schema::edgeLabel)
            .flatMap(label -> schema.family(label).stream())
            .toList();
    List<EdgeLabel> all = named.isEmpty() ? edges() : named;
    String word = step.getDirection().name().toLowerCase(Locale.ROOT) + (step.returnsEdge() ? "E" : "");
    if (here != null && here.stream().anyMatch(EdgeLabel.class::isInstance)) {
        throw bad(
                "%s() phải đi từ đỉnh, nhưng chỗ này đang là %s. Hãy thêm inV() hoặc outV() vào trước",
                word, named(here));
    }
    List<EdgeLabel> possible = all.stream()
            .filter(edge -> here == null || starts(edge, step.getDirection(), here))
            .toList();
    if (possible.isEmpty() && !named.isEmpty() && !here.isEmpty()) {
        EdgeLabel edge = named.getFirst();
        boolean turned = starts(edge, step.getDirection().opposite(), here);
        String advice = "không đi được bằng cạnh này";
        if (turned) {
            String opposite = word.startsWith("out") ? word.replace("out", "in") : word.replace("in", "out");
            advice = "phải dùng " + opposite + "('" + edge.name() + "')";
        }
        throw bad(
                "Cạnh '%s' đi từ '%s' tới '%s', nên từ %s %s",
                edge.name(), edge.sourceLabel(), edge.targetLabel(), named(here), advice);
    }
    if (step.returnsEdge()) {
        return possible;
    }
    return vertices(possible, step.getDirection().opposite());
}
```

- **Dòng 162.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 164.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.
- **Dòng 167.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 168.** `isInstance` của `Class`: đối tượng có thuộc kiểu này không.
- **Dòng 178.** Đi ngược lại thì được không? Được thì câu báo lỗi chỉ luôn cách sửa, AI đọc và viết lại đúng ngay.
- **Dòng 191.** [`GremlinSchemaCheck.vertices`](#gremlinschemacheckvertices): Loại đỉnh ở một đầu cạnh: OUT là đầu đi, IN là đầu tới.

### `GremlinSchemaCheck.ends`

Đã có một cạnh, giờ thử gắn hai đầu của nó vào hai đỉnh của mẫu.

*Ai gọi: [`GremlinSchemaCheck.after`](#gremlinschemacheckafter).*

```java 194
private List<? extends Label> ends(Direction direction, List<? extends Label> here) {
    if (here == null) {
        return null;
    }
    if (here.stream().anyMatch(VertexLabel.class::isInstance)) {
        throw bad(
                "%s chỉ dùng được ngay sau cạnh, nhưng chỗ này đang là %s",
                switch (direction) {
                    case OUT -> "outV()";
                    case IN -> "inV()";
                    case BOTH -> "bothV() và otherV()";
                },
                named(here));
    }
    return vertices(here.stream().map(EdgeLabel.class::cast).toList(), direction);
}
```

- **Dòng 208.** `cast` của `Class`: coi đối tượng là kiểu này.

### `GremlinSchemaCheck.vertices`

Loại đỉnh ở một đầu cạnh: OUT là đầu đi, IN là đầu tới.

*Ai gọi: [`GremlinSchemaCheck.move`](#gremlinschemacheckmove), [`GremlinSchemaCheck.ends`](#gremlinschemacheckends).*

```java 212
private List<VertexLabel> vertices(List<EdgeLabel> edges, Direction end) {
    return schema.vertexLabels().stream()
            .filter(vertex -> edges.stream().anyMatch(edge -> starts(edge, end, List.of(vertex))))
            .toList();
}
```

### `GremlinSchemaCheck.starts`

*Ai gọi: [`GremlinSchemaCheck.move`](#gremlinschemacheckmove), [`GremlinSchemaCheck.vertices`](#gremlinschemacheckvertices).*

```java 218
private static boolean starts(EdgeLabel edge, Direction direction, List<? extends Label> from) {
    return from.stream()
            .map(Label::name)
            .anyMatch(name -> direction != Direction.IN && name.equals(edge.sourceLabel())
                    || direction != Direction.OUT && name.equals(edge.targetLabel()));
}
```

### `GremlinSchemaCheck.edges`

*Ai gọi: [`GremlinSchemaCheck.after`](#gremlinschemacheckafter), [`GremlinSchemaCheck.properties`](#gremlinschemacheckproperties), [`GremlinSchemaCheck.move`](#gremlinschemacheckmove).*

```java 225
private List<EdgeLabel> edges() {
    return schema.edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
            .toList();
}
```

- **Dòng 226.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `GremlinSchemaCheck.has`

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`GremlinSchemaCheck.properties`](#gremlinschemacheckproperties).*

```java 231
private static boolean has(Label label, String key) {
    return label.properties().stream().map(Property::name).anyMatch(key::equals);
}
```

### `GremlinSchemaCheck.named`

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`GremlinSchemaCheck.properties`](#gremlinschemacheckproperties), [`GremlinSchemaCheck.move`](#gremlinschemacheckmove), [`GremlinSchemaCheck.ends`](#gremlinschemacheckends).*

```java 235
private static String named(List<? extends Label> labels) {
    return labels.size() > 3
            ? "nhiều loại " + kind(labels.getFirst())
            : labels.stream()
                    .map(label -> kind(label) + " '" + label.name() + "'")
                    .collect(Collectors.joining(", "));
}
```

### `GremlinSchemaCheck.kind`

*Ai gọi: [`GremlinSchemaCheck.properties`](#gremlinschemacheckproperties), [`GremlinSchemaCheck.named`](#gremlinschemachecknamed).*

```java 243
private static String kind(Label label) {
    return label instanceof VertexLabel ? "đỉnh" : "cạnh";
}
```

## `GremlinVertex.java`

*Lớp, 153 dòng, `query/gremlin/GremlinVertex.java`.*

Đỉnh theo cách nhìn của TinkerPop. Đi qua cạnh thì mới biết ID và loại; thuộc tính chỉ được đọc khi có bước cần tới.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Ngôn ngữ Gremlin (TinkerPop): `Direction` (hướng ra, vào, cả hai), `Edge` (cạnh), `Graph` (cả đồ thị, nhìn từ phía Gremlin), `Vertex` (đỉnh), `VertexProperty` (thuộc tính của đỉnh), `ElementHelper` (tiện ích cho đỉnh và cạnh).

### Khai báo

```java 23
final class GremlinVertex implements Vertex {
    private final GremlinGraph graph;
    private final Object id;
    private final String label;
    private vn.graphplatform.graphdata.model.Vertex loaded;
```

- **Dòng 23.** `implements`: `Vertex` (đỉnh).
- **Dòng 24.** `graph`: [`GremlinGraph`](#gremlingraphjava). Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter).

### `GremlinVertex (tạo)`

*Ai gọi: [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices), [`GremlinGraph.vertices`](#gremlingraphvertices), [`GremlinGraph.addVertex`](#gremlingraphaddvertex).*

```java 29
GremlinVertex(GremlinGraph graph, vn.graphplatform.graphdata.model.Vertex vertex) {
    this(graph, vertex.id(), vertex.label());
    this.loaded = vertex;
}
```

### `GremlinVertex.data`

*Ai gọi: [`GremlinProperties.OfVertex.remove`](#gremlinpropertiesofvertexremove), [`GremlinResults.plain`](#gremlinresultsplain), [`GremlinVertex.properties`](#gremlinvertexproperties), [`GremlinVertex.property`](#gremlinvertexproperty).*

```java 40
vn.graphplatform.graphdata.model.Vertex data() {
    if (loaded == null) {
        vn.graphplatform.graphdata.model.Vertex found = graph.data.vertex(id);
        loaded = found != null ? found : new vn.graphplatform.graphdata.model.Vertex(id, label, Map.of());
    }
    return loaded = graph.data.current(loaded);
}
```

- **Dòng 41.** `if (loaded == null)`: Đi `g.V(1).out()` thì ID và loại của đỉnh kia đã có trong cạnh. Ai hỏi thuộc tính mới đọc đỉnh.
- **Dòng 43.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 45.** [`LimitedGraphSession.current`](../execution/hop-dong.md#limitedgraphsessioncurrent): Bản mới nhất của đỉnh này.

### `GremlinVertex.edges`

*Ai gọi: thư viện, qua `Vertex.edges`.*

```java 48
@Override
public Iterator<Edge> edges(Direction direction, String... labels) {
    return GremlinGraph.iterate(neighbours(direction, labels).map(edge -> new GremlinEdge(graph, edge)));
}
```

- **Dòng 48.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `GremlinVertex.vertices`

*Ai gọi: thư viện, qua `Vertex.vertices`.*

```java 53
@Override
public Iterator<Vertex> vertices(Direction direction, String... labels) {
    return GremlinGraph.iterate(neighbours(direction, labels).map(edge -> {
        boolean out = direction == Direction.OUT
                || direction == Direction.BOTH && edge.source().equals(id);
        return out
                ? new GremlinVertex(graph, edge.target(), edge.targetLabel())
                : new GremlinVertex(graph, edge.source(), edge.sourceLabel());
    }));
}
```

### `GremlinVertex.neighbours`

*Ai gọi: [`GremlinVertex.edges`](#gremlinvertexedges), [`GremlinVertex.vertices`](#gremlinvertexvertices).*

```java 64
private Stream<vn.graphplatform.graphdata.model.Edge> neighbours(Direction direction, String... labels) {
    // Gremlin coi out(null) là không đi theo loại nào, còn danh sách trống là đi theo mọi loại.
    List<String> wanted =
            Arrays.stream(labels).filter(label -> label != null).distinct().toList();
    if (labels.length > 0 && wanted.isEmpty()) {
        return Stream.empty();
    }
    Stream<vn.graphplatform.graphdata.model.Edge> edges =
            graph.data.edges(id, vn.graphplatform.graphdata.model.Direction.valueOf(direction.name()), wanted);
    // Câu có ghi thì lấy hết ra trước, để không vấp phải cạnh do chính nó thêm vào.
    return graph.data.writing() ? edges.toList().stream() : edges;
}
```

- **Dòng 67.** `distinct` của `Stream`: bỏ phần tử trùng.
- **Dòng 74.** Câu có ghi thì gom hết trước, cùng lý do với `steady`.

### `GremlinVertex.properties`

*Ai gọi: thư viện, qua `Vertex.properties`.*

```java 77
@Override
@SuppressWarnings("unchecked")
public <V> Iterator<VertexProperty<V>> properties(String... keys) {
    List<VertexProperty<V>> found = new ArrayList<>();
    data().properties().forEach((key, value) -> {
        if (!GremlinProperties.wanted(key, keys)) {
            return;
        }
        // Mỗi giá trị của một danh sách là một thuộc tính riêng, nên has('thẻ', 'vip') khớp khi có một thẻ là vip.
        Collection<?> values = value instanceof List<?> items ? items : Collections.singletonList(value);
        int index = 0;
        for (Object item : values) {
            found.add(new GremlinProperties.OfVertex<>(this, key, (V) GremlinGraph.shown(item), index++));
        }
    });
    return found.iterator();
}
```

- **Dòng 78.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 82.** [`GremlinProperties.wanted`](#gremlinpropertieswanted): Có đọc thuộc tính này không; không nêu tên nào thì đọc hết.
- **Dòng 89.** `(V) GremlinGraph.shown(item)`: Ép kiểu này không kiểm được lúc chạy nên cần `@SuppressWarnings("unchecked")`. Giao diện của TinkerPop thiết kế như vậy.

### `GremlinVertex.property`

*Ai gọi: thư viện, qua `Vertex.property`.*

```java 95
@Override
@SuppressWarnings("unchecked")
public <V> VertexProperty<V> property(VertexProperty.Cardinality cardinality, String key, V value, Object... meta) {
    if (meta.length > 0) {
        throw VertexProperty.Exceptions.metaPropertiesNotSupported();
    }
    VertexProperty.Cardinality declared = graph.cardinality(key);
    if (cardinality != VertexProperty.Cardinality.single && declared == VertexProperty.Cardinality.single) {
        throw bad("Thuộc tính '%s' chỉ có một giá trị, không dùng được %s", key, cardinality);
    }
    Object before = data().properties().get(key);
    Object now = GremlinGraph.stored(value);
    boolean append = cardinality != VertexProperty.Cardinality.single && before != null && now != null;
    loaded = graph.data
            .editor()
            .updateVertex(id, Collections.singletonMap(key, append ? GremlinGraph.joined(before, now) : now));
    return value == null ? VertexProperty.empty() : new GremlinProperties.OfVertex<>(this, key, value, 0);
}
```

- **Dòng 96.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 109.** [`LimitedGraphSession.editor`](../execution/hop-dong.md#limitedgraphsessioneditor): Để ghi.
- **Dòng 110.** `append ? GremlinGraph.joined(before, now) : now`: Thuộc tính kiểu danh sách thì thêm vào cuối, một giá trị thì thay.

### `GremlinVertex.addEdge`

*Ai gọi: thư viện, qua `Vertex.addEdge`.*

```java 114
@Override
public Edge addEdge(String label, Vertex target, Object... keyValues) {
    return graph.addEdge(label, id, target.id(), keyValues);
}
```

### `GremlinVertex.remove`

*Ai gọi: thư viện, qua `Element.remove`.*

```java 119
@Override
public void remove() {
    graph.data.removeVertex(id);
}
```

- **Dòng 121.** [`LimitedGraphSession.removeVertex`](../execution/hop-dong.md#limitedgraphsessionremovevertex): Xóa đỉnh cùng mọi cạnh của nó, trả về số cạnh.

### `GremlinVertex.id`

*Ai gọi: [`GremlinProperties.OfVertex.id`](#gremlinpropertiesofvertexid), [`GremlinProperties.OfVertex.remove`](#gremlinpropertiesofvertexremove), [`GremlinResults.name`](#gremlinresultsname), [`GremlinGraph.vertices`](#gremlingraphvertices), [`GremlinGraph.edges`](#gremlingraphedges), [`GremlinVertex.addEdge`](#gremlinvertexaddedge). Kiểm thử gọi thẳng: `GremlinTest`.*

```java 124
@Override
public Object id() {
    return id;
}
```

### `GremlinVertex.label`

*Ai gọi: thư viện, qua `Element.label`. Kiểm thử gọi thẳng: `GremlinTest`.*

```java 129
@Override
public String label() {
    return label;
}
```

### `GremlinVertex.graph`

*Ai gọi: [`GremlinProperties.OfVertex.remove`](#gremlinpropertiesofvertexremove).*

```java 134
@Override
public Graph graph() {
    return graph;
}
```

### `GremlinVertex.equals`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 139
@Override
public boolean equals(Object other) {
    return ElementHelper.areEqual(this, other);
}
```

### `GremlinVertex.hashCode`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 144
@Override
public int hashCode() {
    return ElementHelper.hashCode(this);
}
```

### `GremlinVertex.toString`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 149
@Override
public String toString() {
    return "v[" + id + "]";
}
```

### `GremlinVertex.GremlinVertex`

```java 34
GremlinVertex(GremlinGraph graph, Object id, String label) {
    this.graph = graph;
    this.id = id;
    this.label = label;
}
```

## `LabelCountStep.java`

*Lớp, 46 dòng, `query/gremlin/LabelCountStep.java`.*

Đếm đỉnh hoặc cạnh theo loại mà không đọc nội dung của chúng.

`g.V().count()` trên đồ thị một triệu đỉnh: đếm dòng trong bảng `LABEL` thay vì mở từng đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).
- Ngôn ngữ Gremlin (TinkerPop): `Step` (một bước của câu), `Traversal` (cả câu, gồm nhiều bước), `Traverser` (một thứ đang đi qua các bước), `AbstractStep` (khung để tự viết một bước), `FastNoSuchElementException` (báo hết phần tử, không tốn công ghi vết), `StringFactory` (viết đỉnh, cạnh thành chữ).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava).

### Khai báo

```java 13
final class LabelCountStep extends AbstractStep<Object, Long> {
    private final boolean vertices;
    private final List<String> labels;
    private boolean done;
```

- **Dòng 13.** `extends AbstractStep<Object, Long>`: thừa hưởng từ thư viện: khung để tự viết một bước.
- **Dòng 15.** `labels`: danh sách có thứ tự.

### `LabelCountStep (tạo)`

*Ai gọi: [`SearchStrategy.countByLabel`](#searchstrategycountbylabel).*

```java 18
LabelCountStep(Traversal.Admin<?, ?> traversal, boolean vertices, List<String> labels) {
    super(traversal);
    this.vertices = vertices;
    this.labels = labels;
}
```

### `LabelCountStep.processNextStart`

*Ai gọi: thư viện, qua `AbstractStep.processNextStart`.*

```java 24
@Override
@SuppressWarnings({"unchecked", "rawtypes"})
protected Traverser.Admin<Long> processNextStart() {
    if (done) {
        throw FastNoSuchElementException.instance();
    }
    done = true;
    LimitedGraphSession data = ((GremlinGraph) getTraversal().getGraph().orElseThrow()).data;
    long count = vertices ? data.countVertices(labels) : data.countEdges(labels);
    return getTraversal().getTraverserGenerator().generate(count, (Step) this, 1);
}
```

- **Dòng 24.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 25.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo về kiểu thiếu tham số và ép kiểu không kiểm được, vì thư viện ở đây trả về kiểu như vậy.
- **Dòng 27.** `if (done) {`: Bước này chỉ cho ra một con số. TinkerPop báo "hết" bằng ngoại lệ, và dùng sẵn một đối tượng để đỡ tốn.
- **Dòng 32.** [`LimitedGraphSession.countVertices`](../execution/hop-dong.md#limitedgraphsessioncountvertices): Số đỉnh của các loại này, rỗng là mọi loại. [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges): Như `countVertices`, với cạnh.

### `LabelCountStep.reset`

*Ai gọi: thư viện, qua `AbstractStep.reset`.*

```java 36
@Override
public void reset() {
    super.reset();
    done = false;
}
```

### `LabelCountStep.toString`

*Ai gọi: thư viện, qua `AbstractStep.toString`.*

```java 42
@Override
public String toString() {
    return StringFactory.stepString(this, vertices ? "vertex" : "edge", labels);
}
```

## `SearchService.java`

*Lớp, 85 dòng, `query/gremlin/SearchService.java`.*

Tìm đỉnh theo từ, dùng chỉ mục SEARCH: `g.call('search', ['label': 'người', 'key': 'tên', 'text': 'nguyen'])`. Gremlin không có phép so sánh nào nghĩa là "chứa các từ này", nên phần này dùng chỗ TinkerPop dành sẵn để thêm chức năng riêng: bước call().

Gremlin không có phép "chứa các từ này". TinkerPop chừa sẵn bước `call()` để thêm chức năng riêng, ta thêm `call('search', …)`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Ngôn ngữ Gremlin (TinkerPop): `Vertex` (đỉnh), `ServiceFactory` (nơi tạo ra việc đó), `CloseableIterator` (lấy từng phần tử, xong phải đóng).

**Dùng của dự án:** [`Condition`](../graphdata/kieu.md#conditionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`Search`](../graphdata/kieu.md#searchjava).

### Khai báo

```java 23
final class SearchService implements ServiceFactory<Vertex, Vertex>, Service<Vertex, Vertex> {
    static final String NAME = "search";

    private final GremlinGraph graph;

    SearchService(GremlinGraph graph) {
        this.graph = graph;
    }
```

- **Dòng 23.** `implements`: `ServiceFactory<Vertex, Vertex>` (nơi tạo ra việc đó); `Service<Vertex, Vertex>` (việc riêng gọi được bằng bước `call`).
- **Dòng 26.** `graph`: [`GremlinGraph`](#gremlingraphjava). Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter).

### `SearchService.getName`

*Ai gọi: thư viện, qua `ServiceFactory.getName`.*

```java 32
@Override
public String getName() {
    return NAME;
}
```

- **Dòng 32.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SearchService.describeParams`

*Ai gọi: thư viện, qua `ServiceFactory.describeParams`.*

```java 37
@Override
@SuppressWarnings("rawtypes")
public Map describeParams() {
    Map<String, String> parameters = new LinkedHashMap<>();
    parameters.put("label", "loại đỉnh");
    parameters.put("key", "thuộc tính cần tìm trong đó");
    parameters.put("text", "các từ cần tìm");
    return parameters;
}
```

- **Dòng 38.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo dùng kiểu thiếu phần `<…>`, vì thư viện ở đây khai như vậy.

### `SearchService.getSupportedTypes`

*Ai gọi: thư viện, qua `ServiceFactory.getSupportedTypes`.*

```java 47
@Override
public Set<Type> getSupportedTypes() {
    return Set.of(Type.Start);
}
```

### `SearchService.getType`

*Ai gọi: thư viện, qua `Service.getType`.*

```java 52
@Override
public Type getType() {
    return Type.Start;
}
```

### `SearchService.createService`

*Ai gọi: thư viện, qua `ServiceFactory.createService`.*

```java 57
@Override
@SuppressWarnings("rawtypes")
public Service<Vertex, Vertex> createService(boolean start, Map parameters) {
    check(start, "Bước call('search', …) phải đứng ngay sau g");
    return this;
}
```

- **Dòng 58.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo dùng kiểu thiếu phần `<…>`, vì thư viện ở đây khai như vậy.
- **Dòng 60.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `SearchService.execute`

*Ai gọi: thư viện, qua `Service.execute`.*

```java 64
@Override
@SuppressWarnings("rawtypes")
public CloseableIterator<Vertex> execute(ServiceCallContext context, Map parameters) {
    Condition words = new Condition(text(parameters, "key"), Operator.SEARCH, text(parameters, "text"));
    graph.data.schema().property(words.property());
    return CloseableIterator.of(
            graph.searchVertices(new Search(List.of(text(parameters, "label")), List.of(words)), any -> true));
}
```

- **Dòng 65.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo dùng kiểu thiếu phần `<…>`, vì thư viện ở đây khai như vậy.
- **Dòng 70.** [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices): Tìm đỉnh, đọc tới đâu lấy tới đó.

### `SearchService.text`

*Ai gọi: [`SearchService.execute`](#searchserviceexecute).*

```java 73
private static String text(Map<?, ?> parameters, String name) {
    if (parameters.get(name) instanceof String text && !text.isBlank()) {
        return text;
    }
    throw bad(
            "call('search', …) cần '%s', ví dụ g.call('search', ['label': 'người', "
                    + "'key': 'tên', 'text': 'nguyễn'])",
            name);
}
```

- **Dòng 74.** `isBlank` của `String`: trống hoặc toàn dấu cách.

### `SearchService.close`

*Ai gọi: thư viện, qua `ServiceFactory.close`.*

```java 83
@Override
public void close() {}
```

## `SearchStep.java`

*Lớp, 131 dòng, `query/gremlin/SearchStep.java`.*

Bước V() hoặc E() đã gộp các điều kiện has() đứng sau, để tìm bằng chỉ mục.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Optional` (có thể có, có thể không, thay cho trả về null).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Ngôn ngữ Gremlin (TinkerPop): `Compare` (so sánh bằng, lớn hơn, nhỏ hơn), `Contains` (nằm trong danh sách hay không), `P` (một điều kiện), `HasContainerHolder` (bước có giữ điều kiện lọc), `GraphStep` (bước `V()` hoặc `E()`), `HasContainer` (một điều kiện lọc: tên và cách so), `AndP` (hai điều kiện cùng đúng), `Element` (đỉnh hoặc cạnh), `StringFactory` (viết đỉnh, cạnh thành chữ), `IteratorUtils` (tiện ích cho `Iterator`).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`Search`](../graphdata/kieu.md#searchjava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 28
final class SearchStep<S, E extends Element> extends GraphStep<S, E> implements HasContainerHolder<S, E> {
    private final List<HasContainer> conditions = new ArrayList<>();
```

- **Dòng 28.** `extends GraphStep<S, E>`: thừa hưởng từ thư viện: bước `V()` hoặc `E()`. `implements`: `HasContainerHolder<S, E>` (bước có giữ điều kiện lọc).
- **Dòng 29.** `conditions`: danh sách có thứ tự.

### `SearchStep (tạo)`

*Ai gọi: [`SearchStrategy.fold`](#searchstrategyfold).*

```java 31
SearchStep(GraphStep<S, E> step) {
    super(step.getTraversal(), step.getReturnClass(), step.isStartStep(), step.getIds());
    step.getLabels().forEach(this::addLabel);
    setIteratorSupplier(this::find);
}
```

- **Dòng 33.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `SearchStep.find`

*Ai gọi: [`SearchStep`](#searchstep-tạo).*

```java 37
@SuppressWarnings("unchecked")
private Iterator<E> find() {
    GremlinGraph graph = (GremlinGraph) getTraversal().getGraph().orElseThrow();
    // Điều kiện đưa xuống miền element có thể nới hơn điều kiện gốc nên luôn kiểm lại.
    Predicate<Element> matches = element -> HasContainer.testAll(element, conditions);
    if (ids == null) {
        return Collections.emptyIterator();
    }
    if (ids.length > 0) {
        return IteratorUtils.filter(
                (Iterator<E>) (returnsVertex() ? graph.vertices(ids) : graph.edges(ids)), matches::test);
    }
    Search search = search(graph.data.schema());
    return (Iterator<E>)
            (returnsVertex() ? graph.searchVertices(search, matches) : graph.searchEdges(search, matches));
}
```

- **Dòng 37.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 41.** Chỉ mục có thể trả thừa, nên kiểm lại bằng chính điều kiện gốc của TinkerPop.
- **Dòng 51.** [`GremlinGraph.searchVertices`](#gremlingraphsearchvertices): Tìm đỉnh, đọc tới đâu lấy tới đó.

### `SearchStep.search`

*Ai gọi: [`SearchStep.find`](#searchstepfind).*

```java 54
private Search search(Schema schema) {
    List<Condition> usable = conditions.stream()
            .filter(SearchStrategy::isProperty)
            .map(has -> condition(schema.property(has.getKey()), has.getPredicate()))
            .flatMap(Optional::stream)
            .toList();
    return new Search(labels(), usable);
}
```

- **Dòng 56.** [`SearchStrategy.isProperty`](#searchstrategyisproperty): Điều kiện về một thuộc tính có khai báo, nên có thể tìm bằng chỉ mục.

### `SearchStep.labels`

*Ai gọi: [`SearchStep.search`](#searchstepsearch), [`SearchStep.onlyLabels`](#searchsteponlylabels), [`SearchStrategy.countByLabel`](#searchstrategycountbylabel).*

```java 63
List<String> labels() {
    return conditions.stream()
            .filter(SearchStrategy::isLabel)
            .map(SearchStrategy::labels)
            .filter(names -> !names.isEmpty())
            .findFirst()
            .orElse(List.of());
}
```

- **Dòng 66.** [`SearchStrategy.labels`](#searchstrategylabels): Tên các loại mà điều kiện này chấp nhận, hoặc rỗng nếu nó không liệt kê ra.

### `SearchStep.onlyLabels`

Không hỏi gì ngoài một danh sách loại.

*Ai gọi: [`SearchStrategy.countByLabel`](#searchstrategycountbylabel).*

```java 73
boolean onlyLabels() {
    return ids != null
            && ids.length == 0
            && (conditions.isEmpty()
                    || conditions.size() == 1
                            && SearchStrategy.isLabel(conditions.getFirst())
                            && !labels().isEmpty());
}
```

### `SearchStep.condition`

*Ai gọi: [`SearchStep.search`](#searchstepsearch).*

```java 82
private static Optional<Condition> condition(PropertyKey key, P<?> predicate) {
    Object comparison = predicate.getBiPredicate();
    Operator operator = switch (comparison) {
        case Compare.eq -> key.cardinality() == PropertyKey.Cardinality.SINGLE ? Operator.EQ : Operator.CONTAINS;
        case Compare.gt -> Operator.GT;
        case Compare.gte -> Operator.GTE;
        case Compare.lt -> Operator.LT;
        case Compare.lte -> Operator.LTE;
        case Contains.within -> Operator.IN;
        default -> null;
    };
    return operator == null
            ? Optional.empty()
            : LimitedGraphSession.condition(key, operator, GremlinGraph.stored(predicate.getValue()));
}
```

- **Dòng 85.** Với danh sách, "bằng vip" trong Gremlin nghĩa là "có một phần tử là vip".
- **Dòng 91.** `default -> null;`: Phép so lạ thì không đưa xuống kho, chỉ lọc ở trên. Chậm hơn nhưng vẫn đúng.
- **Dòng 94.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 95.** [`LimitedGraphSession.condition`](../execution/hop-dong.md#limitedgraphsessioncondition): Đổi một phép so sánh trong câu thành điều kiện mà miền element tìm được, có thể bằng chỉ mục.

### `SearchStep.getHasContainers`

*Ai gọi: [`SearchStrategy.inspect`](#searchstrategyinspect).*

```java 98
@Override
public List<HasContainer> getHasContainers() {
    return Collections.unmodifiableList(conditions);
}
```

- **Dòng 98.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `SearchStep.addHasContainer`

*Ai gọi: [`SearchStrategy.fold`](#searchstrategyfold), [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 103
@Override
public void addHasContainer(HasContainer condition) {
    // between(1, 5) là hai điều kiện, tách ra thì mỗi cái đều tìm được bằng chỉ mục.
    if (condition.getPredicate() instanceof AndP<?> all) {
        all.getPredicates().forEach(part -> addHasContainer(new HasContainer(condition.getKey(), part)));
    } else {
        conditions.add(condition);
    }
}
```

- **Dòng 106.** `if (condition.getPredicate() instanceof AndP<?> all)`: Tách `between(1, 5)` thành `>= 1` và `< 5`.

### `SearchStep.hashCode`

*Ai gọi: thư viện, qua `GraphStep.hashCode`.*

```java 113
@Override
public int hashCode() {
    return super.hashCode() ^ conditions.hashCode();
}
```

### `SearchStep.equals`

*Ai gọi: thư viện, qua `AbstractStep.equals`.*

```java 118
@Override
public boolean equals(Object other) {
    return super.equals(other);
}
```

### `SearchStep.toString`

*Ai gọi: thư viện, qua `GraphStep.toString`.*

```java 123
@Override
public String toString() {
    return StringFactory.stepString(
            this,
            returnClass.getSimpleName().toLowerCase(Locale.ROOT),
            ids == null ? List.of() : List.of(ids),
            conditions);
}
```

## `SearchStrategy.java`

*Lớp, 210 dòng, `query/gremlin/SearchStrategy.java`.*

Sửa câu trước khi TinkerPop chạy: chặn bước không được phép, kiểm tra tên loại và tên thuộc tính, và gộp các bước has() vào bước tìm đứng ngay trước để tìm được bằng chỉ mục thay vì đọc hết đồ thị.

Phần tối ưu quan trọng nhất cho Gremlin. Không có nó thì `g.V().has('ten','An')` đọc **mọi** đỉnh rồi lọc. Có nó thì điều kiện được gộp vào bước tìm và đi bằng chỉ mục.

```text
trước:  V()  →  hasLabel('nguoi')  →  has('ten','An')  →  out('quen')
sau:    SearchStep[nguoi, ten = An]  →  out('quen')
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Ngôn ngữ Gremlin (TinkerPop): `VertexComputing` (bước cần chạy trên toàn đồ thị), `Compare` (so sánh bằng, lớn hơn, nhỏ hơn), `Contains` (nằm trong danh sách hay không), `P` (một điều kiện), `Step` (một bước của câu), `Traversal` (cả câu, gồm nhiều bước), `ProviderOptimizationStrategy` (chỗ cho kho dữ liệu tự viết lại câu), `HasContainerHolder` (bước có giữ điều kiện lọc), `Mutating` (bước có ghi dữ liệu), `ReadWriting` (bước vừa đọc vừa ghi), `HasStep` (bước `has`), `CountGlobalStep` (bước `count`), `ElementMapStep` (bước `elementMap`), `GraphStep` (bước `V()` hoặc `E()`), `NoOpBarrierStep` (gom các thứ giống nhau lại cho nhanh), `PropertiesStep` (bước `values`, `properties`), `PropertyMapStep` (bước `valueMap`), `SubgraphStep` (bước `subgraph`), `HasContainer` (một điều kiện lọc: tên và cách so), `AbstractTraversalStrategy` (khung để tự viết cách tối ưu), `ConnectiveP` (điều kiện ghép), `TraversalHelper` (tiện ích thêm, bớt, thay bước), `Graph` (cả đồ thị, nhìn từ phía Gremlin), `T` (các tên đặc biệt: mã, loại).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 46
final class SearchStrategy extends AbstractTraversalStrategy<ProviderOptimizationStrategy>
        implements ProviderOptimizationStrategy {
    static final SearchStrategy INSTANCE = new SearchStrategy();

    private SearchStrategy() {}
```

- **Dòng 46.** `extends AbstractTraversalStrategy<ProviderOptimizationStrategy>`: thừa hưởng từ thư viện: khung để tự viết cách tối ưu. `implements`: `ProviderOptimizationStrategy` (chỗ cho kho dữ liệu tự viết lại câu).

### `SearchStrategy.apply`

*Ai gọi: thư viện, qua `TraversalStrategy.apply`.*

```java 52
@Override
public void apply(Traversal.Admin<?, ?> traversal) {
    // Những thứ như by('name') cũng là một traversal, nhưng không có bước nào và không gắn với đồ thị.
    if (traversal.getSteps().isEmpty()) {
        return;
    }
    LimitedGraphSession data = ((GremlinGraph)
                    TraversalHelper.getRootTraversal(traversal).getGraph().orElseThrow())
            .data;
    for (Step<?, ?> step : List.copyOf(traversal.getSteps())) {
        inspect(step, data);
    }
    for (GraphStep<?, ?> step : TraversalHelper.getStepsOfClass(GraphStep.class, traversal)) {
        fold(step, traversal);
    }
    if (traversal.isRoot()) {
        countByLabel(traversal);
    }
}
```

- **Dòng 52.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 61.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 67.** `if (traversal.isRoot()) {`: Câu con thì không đụng, vì nó chạy một lần cho mỗi phần tử.
- **Dòng 68.** [`SearchStrategy.countByLabel`](#searchstrategycountbylabel): `g.V().count()` và `g.V().hasLabel('x').count()` chỉ cần đếm khóa, không phải đọc từng đỉnh.

### `SearchStrategy.inspect`

*Ai gọi: [`SearchStrategy.apply`](#searchstrategyapply).*

```java 72
private static void inspect(Step<?, ?> step, LimitedGraphSession data) {
    Schema schema = data.schema();
    switch (step) {
        case ReadWriting _ -> throw bad("Không dùng được io() vì nó đọc ghi file trên máy chủ");
        case VertexComputing _ ->
            throw bad("Câu Gremlin ở đây không chạy được các bước tính trên cả "
                    + "đồ thị như pageRank(), shortestPath()");
        case SubgraphStep _ ->
            throw bad("Không dùng được subgraph(). Muốn lấy một phần đồ thị thì trả về cạnh, ví dụ g.V(1).bothE()");
        // Phải biết câu có ghi ngay từ đầu. Đợi tới lúc chạy thì phần ghi có thể nằm sau chỗ đã lấy đủ kết quả.
        case Mutating<?> _ -> data.editor();
        case HasContainerHolder<?, ?> holder ->
            List.copyOf(holder.getHasContainers()).forEach(has -> prepare(holder, has, schema));
        case PropertiesStep<?> properties -> checkKnown(schema, properties.getPropertyKeys());
        case PropertyMapStep<?, ?> properties -> checkKnown(schema, properties.getPropertyKeys());
        case ElementMapStep<?, ?> properties -> checkKnown(schema, properties.getPropertyKeys());
        default -> {}
    }
}
```

- **Dòng 75.** `case ReadWriting _ -> throw bad(`: Bước `io()` đọc ghi file trên máy chủ. Cấm hẳn.
- **Dòng 82.** `case Mutating<?> _ -> data.editor();`: Có bước ghi thì đòi quyền ghi ngay. Đang chạy chế độ đọc thì dòng này ném [`WriteNeeded`](../execution/hop-dong.md#writeneededjava) và cả câu làm lại trong giao dịch ghi, trước khi có gì xảy ra.
- **Dòng 85.** [`SearchStrategy.checkKnown`](#searchstrategycheckknown): Tên null thì TinkerPop coi như một thuộc tính không ai có.

### `SearchStrategy.checkKnown`

Tên null thì TinkerPop coi như một thuộc tính không ai có.

*Ai gọi: [`SearchStrategy.inspect`](#searchstrategyinspect).*

```java 93
private static void checkKnown(Schema schema, String[] keys) {
    Stream.of(keys)
            .filter(key -> key != null && !AlgorithmResults.isResult(key))
            .forEach(schema::property);
}
```

- **Dòng 95.** [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 96.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `SearchStrategy.prepare`

*Ai gọi: [`SearchStrategy.inspect`](#searchstrategyinspect).*

```java 99
private static void prepare(HasContainerHolder<?, ?> holder, HasContainer has, Schema schema) {
    if (isLabel(has)) {
        List<String> names = labels(has);
        List<String> real = names.stream()
                .flatMap(name -> family(name, schema))
                .distinct()
                .toList();
        if (real.equals(names)) {
            return;
        }
        holder.removeHasContainer(has);
        holder.addHasContainer(new HasContainer(has.getKey(), P.within(real)));
    } else if (isProperty(has)) {
        fit(has.getPredicate(), schema.property(has.getKey()));
    }
}
```

- **Dòng 101.** [`SearchStrategy.labels`](#searchstrategylabels): Tên các loại mà điều kiện này chấp nhận, hoặc rỗng nếu nó không liệt kê ra.
- **Dòng 103.** [`SearchStrategy.family`](#searchstrategyfamily): Cạnh chỉ mang tên loại con, nên hỏi loại cha phải đổi ra tên các loại con.
- **Dòng 110.** Hỏi loại cha thì đổi thành "là một trong các loại con".
- **Dòng 111.** [`SearchStrategy.isProperty`](#searchstrategyisproperty): Điều kiện về một thuộc tính có khai báo, nên có thể tìm bằng chỉ mục.
- **Dòng 112.** [`SearchStrategy.fit`](#searchstrategyfit): Đổi giá trị cần so về đúng kiểu của thuộc tính, ví dụ ngày viết dưới dạng chữ.

### `SearchStrategy.isLabel`

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`SearchStep.labels`](#searchsteplabels), [`SearchStep.onlyLabels`](#searchsteponlylabels), [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 116
static boolean isLabel(HasContainer has) {
    return T.label.getAccessor().equals(has.getKey());
}
```

### `SearchStrategy.isProperty`

Điều kiện về một thuộc tính có khai báo, nên có thể tìm bằng chỉ mục.

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`SearchStep.search`](#searchstepsearch), [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 121
static boolean isProperty(HasContainer has) {
    return has.getKey() != null && !Graph.Hidden.isHidden(has.getKey()) && !AlgorithmResults.isResult(has.getKey());
}
```

### `SearchStrategy.labels`

Tên các loại mà điều kiện này chấp nhận, hoặc rỗng nếu nó không liệt kê ra.

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`SearchStep.labels`](#searchsteplabels), [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 126
static List<String> labels(HasContainer has) {
    if (has.getBiPredicate() == Compare.eq && has.getValue() instanceof String name) {
        return List.of(name);
    }
    if (has.getBiPredicate() == Contains.within && has.getValue() instanceof Collection<?> names) {
        return names.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList();
    }
    return List.of();
}
```

### `SearchStrategy.family`

Cạnh chỉ mang tên loại con, nên hỏi loại cha phải đổi ra tên các loại con.

*Ai gọi: [`GremlinSchemaCheck.keep`](#gremlinschemacheckkeep), [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 140
static Stream<String> family(String name, Schema schema) {
    if (schema.vertexLabels().stream().anyMatch(label -> label.name().equals(name))) {
        return Stream.of(name);
    }
    List<String> names = Stream.concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
            .map(Label::name)
            .toList();
    check(names.contains(name), "Chưa khai báo loại đỉnh hay loại cạnh '%s'%s", name, Names.hint(name, names));
    return schema.family(schema.edgeLabel(name)).stream().map(EdgeLabel::name);
}
```

- **Dòng 141.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 144.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 147.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. [`Names.hint`](../shared/chung.md#nameshint): Lời gợi ý khi gõ tên không có: ".
- **Dòng 148.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `SearchStrategy.fit`

Đổi giá trị cần so về đúng kiểu của thuộc tính, ví dụ ngày viết dưới dạng chữ.

*Ai gọi: [`SearchStrategy.prepare`](#searchstrategyprepare).*

```java 152
@SuppressWarnings("unchecked")
private static void fit(P<?> predicate, PropertyKey key) {
    if (predicate instanceof ConnectiveP<?> group) {
        group.getPredicates().forEach(part -> fit(part, key));
    } else if (predicate.getBiPredicate() instanceof Compare || predicate.getBiPredicate() instanceof Contains) {
        Object value = predicate.getValue();
        ((P<Object>) predicate)
                .setValue(
                        value instanceof Collection<?> items
                                ? items.stream().map(item -> fit(item, key)).toList()
                                : fit(value, key));
    }
}
```

- **Dòng 152.** [`@SuppressWarnings`](../annotation.md#suppresswarnings) Tắt cảnh báo ép kiểu mà Java không tự kiểm được lúc chạy. Đoạn mã quanh đó bảo đảm kiểu là đúng.
- **Dòng 154.** `if (predicate instanceof ConnectiveP<?> group)`: `P.gt(1).and(P.lt(5))` là một nhóm. Đi vào từng phần, gọi lại chính mình.

### `SearchStrategy.fit (2)`

*Ai gọi: [`SearchStrategy.fit`](#searchstrategyfit).*

```java 166
private static Object fit(Object value, PropertyKey key) {
    if (value == null) {
        return null;
    }
    return switch (key.dataType()) {
        case DATE, UUID -> GremlinGraph.shown(Values.parse(key.name(), key.dataType(), GremlinGraph.stored(value)));
        // 1.1 kiểu double không bằng 1.1 kiểu float.
        case FLOAT -> value instanceof Number number ? (Object) number.floatValue() : value;
        default -> value;
    };
}
```

- **Dòng 171.** [`GremlinGraph.shown`](#gremlingraphshown): TinkerPop tính toán ngày giờ bằng OffsetDateTime. [`Values.parse`](../schema/kieu.md#valuesparse-2): Giá trị đúng kiểu `type`.
- **Dòng 173.** Người gõ `1.1` là `double`. Đổi sang `float` cho cùng độ chính xác thì mới bằng nhau.

### `SearchStrategy.fold`

*Ai gọi: [`SearchStrategy.apply`](#searchstrategyapply).*

```java 178
private static <S, E extends org.apache.tinkerpop.gremlin.structure.Element> void fold(
        GraphStep<S, E> step, Traversal.Admin<?, ?> traversal) {
    SearchStep<S, E> search = new SearchStep<>(step);
    TraversalHelper.replaceStep(step, search, traversal);
    for (Step<?, ?> next = search.getNextStep();
            next instanceof HasStep || next instanceof NoOpBarrierStep;
            next = next.getNextStep()) {
        if (!(next instanceof HasStep<?> has)) {
            continue;
        }
        has.getHasContainers().stream()
                .filter(condition -> !GraphStep.processHasContainerIds(search, condition))
                .forEach(search::addHasContainer);
        TraversalHelper.copyLabels(next, next.getPreviousStep(), false);
        traversal.removeStep(next);
    }
}
```

- **Dòng 191.** Người dùng có thể đặt tên bước bằng `as('a')`. Bỏ bước đi nhưng phải giữ tên, chuyển sang bước trước.

### `SearchStrategy.countByLabel`

`g.V().count()` và `g.V().hasLabel('x').count()` chỉ cần đếm khóa, không phải đọc từng đỉnh.

*Ai gọi: [`SearchStrategy.apply`](#searchstrategyapply).*

```java 197
private static void countByLabel(Traversal.Admin<?, ?> traversal) {
    if (traversal.getSteps().size() < 2
            || !(traversal.getStartStep() instanceof SearchStep<?, ?> search)
            || !(search.getNextStep() instanceof CountGlobalStep<?> count)
            || !search.onlyLabels()) {
        return;
    }
    LabelCountStep all = new LabelCountStep(traversal, search.returnsVertex(), search.labels());
    TraversalHelper.copyLabels(count, all, false);
    traversal.removeStep(count);
    traversal.removeStep(search);
    traversal.addStep(0, all);
}
```

- **Dòng 201.** [`SearchStep.onlyLabels`](#searchsteponlylabels): Không hỏi gì ngoài một danh sách loại.

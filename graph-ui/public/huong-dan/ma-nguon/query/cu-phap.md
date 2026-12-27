# Cypher: đọc câu và kiểm tra nghĩa

Thuộc module [`query`](../query.md).

Trang này có 17 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`CypherEngine.java`](#cypherenginejava) | Bean | Chạy câu Cypher: `CypherParser` đọc câu thành cây, rồi `Interpreter` chạy cây đó. |
| [`Clause.java`](#clausejava) | Sealed interface | Một mệnh đề của câu Cypher. |
| [`CypherParser.java`](#cypherparserjava) | Lớp | Đọc câu Cypher thành cây cú pháp. |
| [`Expr.java`](#exprjava) | Sealed interface | Cây cú pháp của một biểu thức. |
| [`ExpressionParser.java`](#expressionparserjava) | Lớp | Đọc biểu thức. |
| [`ExprText.java`](#exprtextjava) | Lớp | Viết cây cú pháp trở lại thành chữ, để người xem biết mỗi bước ứng với phần nào của câu. |
| [`ExprVariables.java`](#exprvariablesjava) | Lớp | Tìm xem một biểu thức cần những biến nào, để biết lúc nào thì tính được nó. |
| [`Pattern.java`](#patternjava) | Record | Một mẫu đường đi: `nodes[0] edges[0] nodes[1] edges[1] nodes[2]…` |
| [`PatternParser.java`](#patternparserjava) | Lớp | Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`. |
| [`Procedure.java`](#procedurejava) | Enum | Những thủ tục có sẵn, gọi bằng `CALL tên()`. |
| [`Token.java`](#tokenjava) | Record | Một từ hoặc một dấu trong câu, kèm vị trí để báo lỗi. |
| [`TokenReader.java`](#tokenreaderjava) | Lớp | Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc. |
| [`ValueParser.java`](#valueparserjava) | Lớp | Đọc một giá trị đứng riêng: hằng số, biến, tham số, danh sách, CASE, lời gọi hàm, câu hỏi con. |
| [`AggregateCalls.java`](#aggregatecallsjava) | Lớp | Nhận ra những chỗ gọi hàm gộp, tức là hàm lấy nhiều dòng để ra một giá trị, trong một biểu thức. |
| [`CypherSchemaCheck.java`](#cypherschemacheckjava) | Lớp | Tìm những chỗ đúng luật Cypher nhưng chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hoặc hỏi thuộc tính mà loại đó không có. |
| [`SemanticChecker.java`](#semanticcheckerjava) | Lớp | Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ. |
| [`VariableKind.java`](#variablekindjava) | Enum | Một biến của câu mang thứ gì, biết được trước khi chạy. |

## `CypherEngine.java`

*Bean, 51 dòng, `query/cypher/CypherEngine.java`.*

Chạy câu Cypher: `CypherParser` đọc câu thành cây, rồi `Interpreter` chạy cây đó.

Lớp cài đặt [`QueryEngine`](hop-dong.md#queryenginejava) cho Cypher. Rất mỏng: đọc câu bằng [`CypherParser`](#cypherparserjava), chạy bằng [`Interpreter`](chay.md#interpreterjava).

**Mượn từ thư viện**

- Nhiều luồng cùng chạy: `AtomicReference` (ô chứa một đối tượng, thay thế một phát).
- Hàm truyền như giá trị: `Consumer` (nhận một thứ, không trả gì).

**Dùng của dự án:** [`ExecutionService`](../execution/hop-dong.md#executionservicejava), [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`QueryEngine`](hop-dong.md#queryenginejava), [`CypherSchemaCheck`](#cypherschemacheckjava), [`Functions`](gia-tri.md#functionsjava), [`Interpreter`](chay.md#interpreterjava), [`Clause`](#clausejava), [`CypherParser`](#cypherparserjava), [`Language`](hop-dong.md#languagejava), [`Query`](hop-dong.md#queryjava).

### Khai báo

```java 21
@Component
class CypherEngine implements QueryEngine {
```

- **Dòng 21.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 22.** `implements`: [`QueryEngine`](hop-dong.md#queryenginejava) (Hiểu và chạy một ngôn ngữ truy vấn).

### `CypherEngine.language`

*Làm theo lời hứa của [`QueryEngine.language`](hop-dong.md#queryenginejava). Ai gọi: [`CypherFilter`](../algorithm/may-toan-do-thi.md#cypherfilter-tạo), [`QueryEngines`](hop-dong.md#queryengines-tạo). Kiểm thử gọi thẳng: `Lab`, `SpeedCheck`.*

```java 23
@Override
public Language language() {
    return Language.CYPHER;
}
```

- **Dòng 23.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `CypherEngine.run`

*Làm theo lời hứa của [`QueryEngine.run`](hop-dong.md#queryenginejava). Ai gọi: [`CypherFilter.run`](../algorithm/may-toan-do-thi.md#cypherfilterrun), [`QueryEngines.run`](hop-dong.md#queryenginesrun). Kiểm thử gọi thẳng: `Lab`, `SpeedCheck`.*

```java 28
@Override
public void run(LimitedGraphSession data, Query query, Output output) {
    parsed(query, statement -> Interpreter.run(data, statement, output));
}
```

- **Dòng 30.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `CypherEngine.verify`

*Làm theo lời hứa của [`QueryEngine.verify`](hop-dong.md#queryenginejava). Ai gọi: [`QueryEngines.verify`](hop-dong.md#queryenginesverify).*

```java 33
@Override
public Query verify(LimitedGraphSession data, Query query) {
    AtomicReference<String> text = new AtomicReference<>();
    parsed(query, statement -> {
        check(!statement.writes(), "Câu Cypher này có lệnh ghi. %s", ExecutionService.READ_ONLY);
        Interpreter.verify(data, statement);
        text.set(CypherSchemaCheck.repair(data, statement, query.text()));
    });
    return new Query(query.language(), text.get(), query.parameters());
}
```

- **Dòng 35.** `AtomicReference<String> text = new AtomicReference<>();`: Cái hộp để mang giá trị ra khỏi lambda.
- **Dòng 36.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 37.** Hỏi cây cú pháp, không tìm chữ `DELETE` trong câu. Chữ đó có thể là tên người trong dấu nháy.
- **Dòng 38.** [`Interpreter.verify`](chay.md#interpreterverify): Kiểm tra cả câu mà không chạy mệnh đề nào.
- **Dòng 39.** [`CypherSchemaCheck.repair`](#cypherschemacheckrepair): Sửa những cạnh mà schema cho biết chắc phải viết thế nào: xoay mũi tên viết ngược, và thêm đoạn đường bị bỏ qua.

### `CypherEngine.parsed`

*Ai gọi: [`CypherEngine.run`](#cypherenginerun), [`CypherEngine.verify`](#cypherengineverify).*

```java 44
private static void parsed(Query query, Consumer<Clause.Statement> work) {
    try {
        work.accept(CypherParser.parse(query.text(), query.parameters(), Functions::verify));
    } catch (StackOverflowError e) {
        throw bad("Câu Cypher lồng nhau quá sâu");
    }
}
```

- **Dòng 46.** [`Functions.verify`](gia-tri.md#functionsverify): Kiểm tra tên hàm và số đối số ngay khi đọc câu. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 47.** `} catch (StackOverflowError e) {`: Bộ đọc gọi lại chính nó theo độ sâu của câu. Câu có hàng nghìn dấu ngoặc lồng nhau làm tràn ngăn xếp. Bắt được thì chỉ câu đó hỏng. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

## `Clause.java`

*Sealed interface, 103 dòng, `query/cypher/syntax/Clause.java`.*

Một mệnh đề của câu Cypher. Các phần không viết thì là null hoặc danh sách rỗng.

Mỗi mệnh đề là một `record`. `sealed` nghĩa là danh sách này đóng: chỉ những `record` khai báo ở đây mới là `Clause`. Nhờ vậy `switch` trong [`Interpreter`](chay.md#interpreterjava) không cần `default`, và thêm mệnh đề mới mà quên xử lý là **không biên dịch được**.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 6
public sealed interface Clause {
```

- **Dòng 6.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.

### `Clause.writes`

*Người làm thật: [`Clause.Match.writes`](#clausematchwrites), [`Clause.Unwind.writes`](#clauseunwindwrites), [`Clause.Project.writes`](#clauseprojectwrites), [`Clause.Nested.writes`](#clausenestedwrites), [`Clause.Listing.writes`](#clauselistingwrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 7
public default boolean writes() {
    return true;
}
```

- **Dòng 8.** `return true;`: Mặc định là có ghi. Thêm mệnh đề mới mà quên khai báo thì sai về phía an toàn.

### `Clause.Match`

`MATCH` hoặc `OPTIONAL MATCH`, kèm điều kiện `WHERE` của nó.

```java 12
record Match(boolean optional, List<Pattern> patterns, Expr where) implements Clause {
```

- **Dòng 12.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Match.writes`

*Làm theo lời hứa của [`Clause.writes`](#clausewrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 13
@Override
public boolean writes() {
    return false;
}
```

- **Dòng 13.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Clause.Unwind`

`UNWIND list AS variable`: mỗi phần tử của danh sách thành một dòng.

```java 20
record Unwind(Expr list, String variable) implements Clause {
```

- **Dòng 20.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Unwind.writes`

*Làm theo lời hứa của [`Clause.writes`](#clausewrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 21
@Override
public boolean writes() {
    return false;
}
```

### `Clause.Project`

WITH hoặc RETURN.

```java 28
record Project(
        boolean returning,
        boolean distinct,
        boolean everything,
        List<Column> columns,
        List<Order> order,
        Expr skip,
        Expr limit,
        Expr where)
        implements Clause {
```

- **Dòng 28.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Project.writes`

*Làm theo lời hứa của [`Clause.writes`](#clausewrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 38
@Override
public boolean writes() {
    return false;
}
```

### `Clause.Column`

Một cột của WITH hoặc RETURN, ví dụ `p.tên AS người`.

```java 45
record Column(String name, Expr value) {}
```

- **Dòng 45.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Clause.Order`

Một tiêu chí sắp xếp sau `ORDER BY`.

```java 48
record Order(Expr value, boolean descending) {}
```

### `Clause.Create`

`CREATE`: thêm đỉnh và cạnh theo mẫu.

```java 51
record Create(List<Pattern> patterns) implements Clause {}
```

- **Dòng 51.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Merge`

`MERGE`: có rồi thì dùng cái đang có, chưa có thì thêm, và gán khác nhau cho hai trường hợp đó.

```java 54
record Merge(Pattern pattern, List<Assignment> onCreate, List<Assignment> onMatch) implements Clause {}
```

- **Dòng 54.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Set`

SET, và cả REMOVE vì bỏ một thuộc tính cũng là gán null cho nó.

```java 57
record Set(List<Assignment> items) implements Clause {}
```

- **Dòng 57.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Assignment`

- `key`: thuộc tính cần gán, hoặc null khi gán cả một Map
- `replace`: khi gán cả Map: có bỏ những thuộc tính không nằm trong Map không

`SET n.tuoi = 5` có `key` là `tuoi`. `SET n = {…}` thì `key` là null.

```java 63
record Assignment(Expr target, String key, Expr value, boolean replace) {}
```

### `Clause.Delete`

`DELETE` hoặc `DETACH DELETE`. Có `detach` thì xóa luôn các cạnh nối với đỉnh.

```java 66
record Delete(boolean detach, List<Expr> elements) implements Clause {}
```

- **Dòng 66.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Nested`

`CALL { … }`: chạy cả câu bên trong cho từng dòng.

- `imports`: những biến bên ngoài mà câu bên trong thấy; null là viết theo kiểu cũ, lấy từ lệnh WITH đầu tiên

```java 73
record Nested(Statement statement, List<String> imports) implements Clause {
```

- **Dòng 73.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Nested.writes`

*Làm theo lời hứa của [`Clause.writes`](#clausewrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 74
@Override
public boolean writes() {
    return statement.writes();
}
```

### `Clause.Listing`

`CALL db.labels() YIELD label AS variable WHERE …`

Cho những công cụ hay hỏi `CALL db.labels()` để biết có loại gì.

```java 81
record Listing(Procedure procedure, String variable, Expr where) implements Clause {
```

- **Dòng 81.** `implements`: [`Clause`](#clausejava) (Một mệnh đề của câu Cypher).

### `Clause.Listing.writes`

*Làm theo lời hứa của [`Clause.writes`](#clausewrites). Ai gọi: [`Clause.Statement.writes`](#clausestatementwrites), [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 82
@Override
public boolean writes() {
    return false;
}
```

### `Clause.Mode`

Chạy câu, hay chỉ xem câu được chạy thế nào.

`EXPLAIN` chỉ vẽ kế hoạch, `PROFILE` chạy thật rồi vẽ kèm số đo.

```java 89
enum Mode {
    RUN,
    /** Chỉ cho biết câu sẽ chạy thế nào. */
    EXPLAIN,
    /** Chạy thật, và đo từng bước. */
    PROFILE
}
```

- **Dòng 89.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Clause.Statement`

Cả câu. Có nhiều phần khi chúng được nối bằng UNION.

```java 98
record Statement(List<List<Clause>> parts, boolean distinct, Mode mode) {
```

### `Clause.Statement.writes`

*Ai gọi: [`CypherEngine.verify`](#cypherengineverify), [`Interpreter`](chay.md#interpreter-tạo), [`Interpreter.verify`](chay.md#interpreterverify), [`Interpreter.run`](chay.md#interpreterrun-2), [`Clause.Nested.writes`](#clausenestedwrites).*

```java 99
public boolean writes() {
    return parts.stream().flatMap(List::stream).anyMatch(Clause::writes);
}
```

- **Dòng 100.** Chỉ cần một mệnh đề ghi là cả câu ghi. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

## `CypherParser.java`

*Lớp, 353 dòng, `query/cypher/syntax/CypherParser.java`.*

Đọc câu Cypher thành cây cú pháp. Mỗi hàm đọc một quy tắc của văn phạm (Recursive Descent): lớp này đọc các mệnh đề, `PatternParser` đọc mẫu đường đi, `ExpressionParser` đọc biểu thức.

Bước hai: từ dãy từ dựng ra **cây**. Cách viết tên là *Recursive Descent* (đi xuống đệ quy): mỗi quy tắc của ngôn ngữ là một hàm, hàm này gọi hàm kia.

Muốn thêm một lệnh mới vào Cypher thì bắt đầu ở [`CypherParser.clause`](#cypherparserclause).

**Vì sao phép tính có nhiều tầng hàm?** `1 + 2 * 3` phải ra 7. Hàm `sum` gọi `product` để lấy từng vế, nên phép nhân được gom trước. Thứ tự từ yếu tới mạnh:

```text
OR → XOR → AND → NOT → so sánh → IN, CONTAINS → + - → * / % → ^ → dấu âm → .tên [chỉ số] → giá trị
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Clause.Assignment`](#clausejava), [`Clause.Column`](#clausejava), [`Clause.Order`](#clausejava), [`Clause.Statement`](#clausejava), [`Expr.Literal`](#exprjava), [`Expr.PropertyOf`](#exprjava), [`Expr.Variable`](#exprjava), [`Token.Kind`](#tokenjava).

### Khai báo

```java 19
public final class CypherParser {
    private static final List<String> UNSUPPORTED = List.of("LOAD", "USE", "DROP", "SHOW", "FINISH");
```

- **Dòng 20.** `UNSUPPORTED`: danh sách có thứ tự. `of` của `List`: danh sách ghi sẵn, không sửa được. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 29.** `tokens`: [`TokenReader`](#tokenreaderjava). Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc.
- **Dòng 30.** `expressions`: [`ExpressionParser`](#expressionparserjava). Đọc biểu thức.
- **Dòng 31.** `patterns`: [`PatternParser`](#patternparserjava). Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`.

### `CypherParser.FunctionCheck`

Biết có những hàm nào và mỗi hàm cần mấy giá trị. Báo lỗi ở chỗ `at` của câu.

Bộ đọc cần biết có những hàm nào, nhưng danh sách hàm ở thư mục `run`. Nhận qua giao diện này thì `syntax` không phải biết `run`, và không thành vòng phụ thuộc.

```java 23
@FunctionalInterface
public interface FunctionCheck {
    void verify(Token at, String function, boolean distinct, List<Expr> arguments);
}
```

- **Dòng 23.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 25.** `verify`. Ai gọi: [`ValueParser.call`](#valueparsercall).

### `CypherParser (tạo)`

*Ai gọi: [`CypherParser.parse`](#cypherparserparse).*

```java 36
private CypherParser(String text, Map<String, Object> parameters, FunctionCheck functions) {
    this.text = text;
    this.tokens = new TokenReader(text);
    this.expressions = new ExpressionParser(tokens, parameters, functions);
    this.patterns = expressions.patterns();
}
```

- **Dòng 37.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 40.** [`ExpressionParser.patterns`](#expressionparserpatterns): Mẫu và biểu thức lồng vào nhau được, nên hai bên dùng chung một bộ đọc.

### `CypherParser.parse`

*Ai gọi: [`CypherEngine.parsed`](#cypherengineparsed).*

```java 43
public static Statement parse(String text, Map<String, Object> parameters, FunctionCheck functions) {
    CypherParser parser = new CypherParser(text, parameters, functions);
    Statement statement = parser.statement(parser.mode());
    parser.checkEnd();
    return statement;
}
```

### `CypherParser.mode`

*Ai gọi: [`CypherParser.parse`](#cypherparserparse).*

```java 50
private Clause.Mode mode() {
    if (tokens.accept("EXPLAIN")) {
        return Clause.Mode.EXPLAIN;
    }
    return tokens.accept("PROFILE") ? Clause.Mode.PROFILE : Clause.Mode.RUN;
}
```

- **Dòng 50.** `private Clause.Mode mode() {`: Chỉ được viết ở đầu cả câu.
- **Dòng 51.** [`TokenReader.accept`](#tokenreaderaccept): Đúng từ này thì bước qua nó.
- **Dòng 54.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `CypherParser.checkEnd`

*Ai gọi: [`CypherParser.parse`](#cypherparserparse).*

```java 57
private void checkEnd() {
    while (tokens.accept(";")) {
        Token after = tokens.peek();
        if (after.kind() != Kind.END && !after.is(";")) {
            throw after.wrong("mỗi lần chỉ chạy được một câu Cypher");
        }
    }
    Token last = tokens.peek();
    if (last.kind() != Kind.END) {
        throw last.wrong("không hiểu %s ở chỗ này", last);
    }
}
```

- **Dòng 60.** [`Token.is`](#tokenis): Có phải từ khóa hoặc dấu này không.

### `CypherParser.statement`

*Ai gọi: [`CypherParser.parse`](#cypherparserparse), [`CypherParser.nested`](#cypherparsernested).*

```java 70
private Statement statement(Clause.Mode mode) {
    List<List<Clause>> parts = new ArrayList<>();
    Boolean all = null;
    parts.add(part());
    while (tokens.accept("UNION")) {
        boolean keep = tokens.accept("ALL");
        if (all != null && all != keep) {
            throw tokens.previous().wrong("không trộn UNION với UNION ALL trong một câu");
        }
        all = keep;
        parts.add(part());
    }
    return new Statement(parts, all != null && !all, mode);
}
```

- **Dòng 72.** `Boolean all = null;`: Ba trạng thái: chưa gặp `UNION`, gặp `UNION`, gặp `UNION ALL`.

### `CypherParser.part`

*Ai gọi: [`CypherParser.statement`](#cypherparserstatement).*

```java 87
private List<Clause> part() {
    List<Clause> clauses = new ArrayList<>();
    Token start = tokens.peek();
    for (Clause clause = clause(); clause != null; clause = clause()) {
        clauses.add(clause);
        if (clause instanceof Clause.Project project && project.returning()) {
            return clauses;
        }
    }
    if (clauses.isEmpty()) {
        throw start.wrong("câu phải bắt đầu bằng một lệnh như MATCH, CREATE hay RETURN, không phải %s", start);
    }
    if (clauses.getLast().writes()) {
        return clauses;
    }
    // CALL db.labels() đứng một mình thì đưa ra luôn kết quả.
    if (clauses.size() == 1 && clauses.getFirst() instanceof Clause.Listing && nested == 0) {
        clauses.add(new Clause.Project(true, false, true, List.of(), List.of(), null, null, null));
        return clauses;
    }
    // Thường là gõ sai tên lệnh, ví dụ RETUN.
    if (tokens.peek().kind() == Kind.WORD && !tokens.peek().is("UNION")) {
        throw tokens.peek().wrong("không hiểu %s ở chỗ này", tokens.peek());
    }
    throw tokens.peek().wrong("câu phải kết thúc bằng RETURN hoặc một lệnh ghi");
}
```

- **Dòng 99.** `if (clauses.getLast().writes()) {`: Câu ghi không cần `RETURN`. `getLast` của `List`: phần tử cuối.
- **Dòng 103.** `getFirst` của `List`: phần tử đầu.
- **Dòng 104.** Thêm hộ `RETURN *`.

### `CypherParser.clause`

Tra theo từ đầu tiên để biết là lệnh gì.

- Trả về: null nếu chỗ này không bắt đầu một mệnh đề nào

*Ai gọi: [`CypherParser.part`](#cypherparserpart), [`CypherParser.forEach`](#cypherparserforeach).*

```java 115
private Clause clause() {
    Token start = tokens.peek();
    Clause reading = readingClause();
    if (reading != null) {
        return reading;
    }
    Clause writing = writingClause();
    if (writing != null) {
        return writing;
    }
    for (String other : UNSUPPORTED) {
        if (start.is(other)) {
            throw start.wrong("chưa hỗ trợ %s", other);
        }
    }
    return null;
}
```

- **Dòng 125.** `for (kiểu x : danh sách)`: đi qua từng phần tử.

### `CypherParser.readingClause`

*Ai gọi: [`CypherParser.clause`](#cypherparserclause).*

```java 133
private Clause readingClause() {
    if (tokens.accept("OPTIONAL")) {
        tokens.expect("MATCH");
        return match(true);
    }
    if (tokens.accept("MATCH")) {
        return match(false);
    }
    if (tokens.accept("UNWIND")) {
        Expr list = expressions.expression();
        tokens.expect("AS");
        return new Clause.Unwind(list, tokens.variable());
    }
    if (tokens.accept("WITH")) {
        return project(false);
    }
    if (tokens.accept("RETURN")) {
        return project(true);
    }
    if (tokens.accept("CALL")) {
        return tokens.peek().is("(") || tokens.peek().is("{") ? nested() : listing();
    }
    return null;
}
```

- **Dòng 135.** [`TokenReader.expect`](#tokenreaderexpect): Phải là từ này, không thì câu sai.

### `CypherParser.writingClause`

*Ai gọi: [`CypherParser.clause`](#cypherparserclause).*

```java 158
private Clause writingClause() {
    if (tokens.accept("CREATE")) {
        return create();
    }
    if (tokens.accept("MERGE")) {
        return merge();
    }
    if (tokens.accept("SET")) {
        return new Clause.Set(assignments());
    }
    if (tokens.accept("REMOVE")) {
        return new Clause.Set(removals());
    }
    if (tokens.accept("DETACH")) {
        tokens.expect("DELETE");
        return new Clause.Delete(true, expressions.expressions());
    }
    if (tokens.accept("DELETE")) {
        return new Clause.Delete(false, expressions.expressions());
    }
    return tokens.accept("FOREACH") ? forEach() : null;
}
```

- **Dòng 178.** [`CypherParser.forEach`](#cypherparserforeach): `FOREACH (x IN list | …)` chính là `CALL (*) { UNWIND list AS x … }`.

### `CypherParser.create`

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause).*

```java 181
private Clause create() {
    if (!tokens.peek().is("(") && !tokens.next(1).is("=")) {
        throw tokens.peek()
                .wrong("CREATE chỉ thêm đỉnh và cạnh; loại, thuộc tính và chỉ mục được khai báo ở trang Schema");
    }
    return new Clause.Create(patterns.patterns());
}
```

### `CypherParser.nested`

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause).*

```java 189
private Clause nested() {
    List<String> imports = tokens.peek().is("(") ? imports() : null;
    tokens.expect("{");
    nested++;
    Statement statement = statement(Clause.Mode.RUN);
    nested--;
    tokens.expect("}");
    return new Clause.Nested(statement, imports);
}
```

- **Dòng 190.** [`CypherParser.imports`](#cypherparserimports): Những biến bên ngoài mà câu bên trong được dùng, ví dụ `CALL (a, b) { … }`.
- **Dòng 192.** `nested++;`: Nhớ độ sâu, vì trong `CALL { … }` luật đặt tên cột chặt hơn.

### `CypherParser.imports`

Những biến bên ngoài mà câu bên trong được dùng, ví dụ `CALL (a, b) { … }`.

*Ai gọi: [`CypherParser.nested`](#cypherparsernested).*

```java 200
private List<String> imports() {
    List<String> imports = new ArrayList<>();
    tokens.expect("(");
    if (tokens.accept("*")) {
        imports.add("*");
    } else if (!tokens.peek().is(")")) {
        do {
            imports.add(tokens.variable());
        } while (tokens.accept(","));
    }
    tokens.expect(")");
    return imports;
}
```

### `CypherParser.listing`

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause).*

```java 214
private Clause listing() {
    Token start = tokens.peek();
    String title = tokens.dotted("tên thủ tục");
    Procedure procedure = Procedure.find(title)
            .orElseThrow(() -> start.wrong("không có thủ tục %s, chỉ có %s", title, Procedure.titles()));
    if (tokens.accept("(")) {
        tokens.expect(")");
    }
    if (!tokens.accept("YIELD") || tokens.accept("*")) {
        return new Clause.Listing(procedure, procedure.column(), null);
    }
    if (!tokens.peek().is(procedure.column())) {
        throw tokens.peek().wrong("thủ tục %s chỉ có cột %s", title, procedure.column());
    }
    tokens.skip();
    String variable = tokens.accept("AS") ? tokens.variable() : procedure.column();
    return new Clause.Listing(procedure, variable, expressions.where());
}
```

- **Dòng 216.** [`TokenReader.dotted`](#tokenreaderdotted): Tên có thể có dấu chấm, ví dụ `db.labels`.
- **Dòng 218.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. [`Procedure.titles`](#proceduretitles): Tên mọi thủ tục, để liệt kê trong câu báo lỗi.
- **Dòng 228.** [`TokenReader.skip`](#tokenreaderskip): Bỏ qua từ đang đứng.

### `CypherParser.forEach`

`FOREACH (x IN list | …)` chính là `CALL (*) { UNWIND list AS x … }`.

Không viết cách chạy riêng cho `FOREACH` mà dịch nó sang thứ đã có. Tên kỹ thuật: *desugaring*. Ít mã, ít lỗi.
`FOREACH (x IN danh_sách | SET x.đã_xem = true)`. Dịch thành một câu con: lấy từng phần tử rồi chạy các lệnh ghi.

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause).*

```java 234
private Clause forEach() {
    tokens.expect("(");
    String variable = tokens.variable();
    tokens.expect("IN");
    List<Clause> clauses = new ArrayList<>(List.of(new Clause.Unwind(expressions.expression(), variable)));
    tokens.expect("|");
    while (!tokens.peek().is(")")) {
        Token start = tokens.peek();
        Clause clause = clause();
        if (clause == null || !clause.writes()) {
            throw start.wrong("trong FOREACH chỉ dùng được các lệnh ghi như CREATE, MERGE, SET, DELETE");
        }
        clauses.add(clause);
    }
    if (clauses.size() == 1) {
        throw tokens.peek().wrong("FOREACH chưa có lệnh nào để làm");
    }
    tokens.expect(")");
    return new Clause.Nested(new Statement(List.of(clauses), false, Clause.Mode.RUN), List.of("*"));
}
```

- **Dòng 238.** Mượn luôn cách làm của `UNWIND`, không cần viết phần chạy riêng.
- **Dòng 243.** `!clause.writes()`: Trong `FOREACH` không có chỗ nào nhận kết quả, nên lệnh chỉ đọc là vô nghĩa.

### `CypherParser.match`

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause).*

```java 255
private Clause match(boolean optional) {
    List<Pattern> matched = patterns.patterns();
    return new Clause.Match(optional, matched, expressions.where());
}
```

### `CypherParser.project`

Hàm dài nhất, vì `WITH` và `RETURN` gánh nhiều việc: chọn cột, gộp nhóm, bỏ trùng, xếp, cắt, lọc.

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause).*

```java 260
private Clause project(boolean returning) {
    boolean distinct = tokens.accept("DISTINCT");
    List<Column> columns = new ArrayList<>();
    boolean everything = tokens.accept("*");
    if (!everything || tokens.accept(",")) {
        do {
            columns.add(column(returning));
        } while (tokens.accept(","));
    }
    List<Order> order = tokens.accept("ORDER") ? order() : List.of();
    Expr skip = tokens.accept("SKIP") || tokens.accept("OFFSET") ? expressions.expression() : null;
    Expr limit = tokens.accept("LIMIT") ? expressions.expression() : null;
    return new Clause.Project(
            returning, distinct, everything, columns, order, skip, limit, returning ? null : expressions.where());
}
```

- **Dòng 270.** `||` dừng ở vế đúng đầu tiên, nên chỉ một trong hai từ được nuốt.

### `CypherParser.order`

*Ai gọi: [`CypherParser.project`](#cypherparserproject).*

```java 276
private List<Order> order() {
    List<Order> order = new ArrayList<>();
    tokens.expect("BY");
    do {
        Expr value = expressions.expression();
        boolean descending = tokens.accept("DESC") || tokens.accept("DESCENDING");
        if (!descending && !tokens.accept("ASC")) {
            tokens.accept("ASCENDING");
        }
        order.add(new Order(value, descending));
    } while (tokens.accept(","));
    return order;
}
```

### `CypherParser.column`

*Ai gọi: [`CypherParser.project`](#cypherparserproject).*

```java 290
private Column column(boolean returning) {
    Token start = tokens.peek();
    Expr value = expressions.expression();
    if (tokens.accept("AS")) {
        return new Column(tokens.variable(), value);
    }
    if (value instanceof Variable variable) {
        return new Column(variable.name(), value);
    }
    if (!returning || nested > 0) {
        throw start.wrong("trong WITH và trong CALL { … }, mỗi biểu thức phải có tên, hãy thêm AS và một tên");
    }
    return new Column(text.substring(start.start(), tokens.previous().end()), value);
}
```

- **Dòng 296.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 302.** `RETURN count(n)` không đặt tên thì tên cột là đúng đoạn chữ người dùng gõ.

### `CypherParser.merge`

`MERGE (n:người {tên: 'An'}) ON CREATE SET … ON MATCH SET …`

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause).*

```java 305
private Clause merge() {
    Pattern pattern = patterns.pattern();
    List<Assignment> onCreate = new ArrayList<>();
    List<Assignment> onMatch = new ArrayList<>();
    while (tokens.accept("ON")) {
        boolean create = tokens.accept("CREATE");
        if (!create) {
            tokens.expect("MATCH");
        }
        tokens.expect("SET");
        (create ? onCreate : onMatch).addAll(assignments());
    }
    return new Clause.Merge(pattern, onCreate, onMatch);
}
```

- **Dòng 309.** `while (tokens.accept("ON")) {`: Hai phần sau không bắt buộc, viết phần nào trước cũng được.
- **Dòng 315.** `(create ? onCreate : onMatch).addAll(assignments());`: Chọn danh sách rồi thêm vào danh sách đó.

### `CypherParser.assignments`

Ba dạng: `n += {…}` thêm vào, `n.ten = …` sửa một thuộc tính, `n = {…}` thay hết.
Phần sau chữ `SET`, nhiều phép gán cách nhau bằng dấu phẩy.

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause), [`CypherParser.merge`](#cypherparsermerge).*

```java 320
private List<Assignment> assignments() {
    List<Assignment> items = new ArrayList<>();
    do {
        Expr target = expressions.target();
        Token sign = tokens.peek();
        if (tokens.accept("+=")) {
            items.add(new Assignment(target, null, expressions.expression(), false));
        } else {
            tokens.expect("=");
            Expr value = expressions.expression();
            if (target instanceof PropertyOf property) {
                items.add(new Assignment(property.owner(), property.key(), value, false));
            } else if (target instanceof Variable) {
                items.add(new Assignment(target, null, value, true));
            } else {
                throw sign.wrong("bên trái dấu = phải là một thuộc tính, ví dụ n.tên");
            }
        }
    } while (tokens.accept(","));
    return items;
}
```

- **Dòng 323.** [`ExpressionParser.target`](#expressionparsertarget): Thứ đứng bên trái dấu = trong SET, hoặc đứng sau REMOVE.
- **Dòng 330.** `target instanceof PropertyOf property`: `SET n.tuổi = 5`: đổi đúng một thuộc tính.
- **Dòng 333.** `new Assignment(target, null, value, true)`: `SET n = {…}`: thay **hết**. Chữ `true` cuối nghĩa là bỏ những thuộc tính không nhắc tới.

### `CypherParser.removals`

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause).*

```java 342
private List<Assignment> removals() {
    List<Assignment> items = new ArrayList<>();
    do {
        Token start = tokens.peek();
        if (!(expressions.target() instanceof PropertyOf property)) {
            throw start.wrong("REMOVE cần một thuộc tính, ví dụ REMOVE n.tuổi");
        }
        items.add(new Assignment(property.owner(), property.key(), new Literal(null), false));
    } while (tokens.accept(","));
    return items;
}
```

- **Dòng 349.** `new Literal(null)`: `REMOVE n.tuổi` được dịch thành `SET n.tuổi = null`, vì hai câu có cùng nghĩa.

### `CypherParser.text`

```java 28
private final String text;
```

- **Dòng 28.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `CypherParser.tokens`

```java 29
private final TokenReader tokens;
```

### `CypherParser.expressions`

```java 30
private final ExpressionParser expressions;
```

### `CypherParser.patterns`

```java 31
private final PatternParser patterns;
```

### `CypherParser.nested`

```java 34
private int nested;
```

## `Expr.java`

*Sealed interface, 220 dòng, `query/cypher/syntax/Expr.java`.*

Cây cú pháp của một biểu thức.

Cây của một biểu thức. `a.tuoi + 1 > 18` thành:

```text
        GT
       /  \
     ADD   18
    /   \
a.tuoi   1
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `UnaryOperator` (vào và ra cùng kiểu).

### Khai báo

```java 9
public sealed interface Expr {
```

### `Expr.map`

Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

Mẫu quan trọng nhất của file. Mỗi loại nút tự biết các nút con của mình, nên ai muốn đi khắp cây chỉ cần gọi `map` và không phải liệt kê hai chục loại. [`SemanticChecker`](#semanticcheckerjava), [`Aggregation`](chay.md#aggregationjava), [`CypherSchemaCheck`](#cypherschemacheckjava) đều dùng.

*Người làm thật: [`Expr.PropertyOf.map`](#exprpropertyofmap), [`Expr.Item.map`](#expritemmap), [`Expr.Slice.map`](#exprslicemap), [`Expr.HasLabel.map`](#exprhaslabelmap), [`Expr.ListOf.map`](#exprlistofmap), [`Expr.MapOf.map`](#exprmapofmap) và 9 lớp khác. Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 11
default Expr map(UnaryOperator<Expr> change) {
    return this;
}
```

### `Expr.withNames`

Biểu thức nào có trong `names` thì đổi thành biến mang tên đó, kể cả khi nó nằm bên trong.

*Ai gọi: [`Aggregation`](chay.md#aggregation-tạo), [`ProjectionBuilder.describe`](chay.md#projectionbuilderdescribe).*

```java 16
default Expr withNames(Map<Expr, String> names) {
    String name = names.get(this);
    return name != null ? new Variable(name) : map(child -> child.withNames(names));
}
```

- **Dòng 18.** [`Expr.map`](#exprmap): Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

### `Expr.Unary`

Phép tính với một vế.

```java 22
enum Unary {
    NOT,
    NEGATE,
    IS_NULL,
    IS_NOT_NULL
}
```

### `Expr.Binary`

Phép tính với hai vế.

```java 30
enum Binary {
    OR,
    XOR,
    AND,
    EQ,
    NEQ,
    LT,
    LTE,
    GT,
    GTE,
    STARTS_WITH,
    ENDS_WITH,
    CONTAINS,
    REGEX,
    IN,
    ADD,
    SUBTRACT,
    MULTIPLY,
    DIVIDE,
    MODULO,
    POWER
}
```

### `Expr.Quantifier`

Bao nhiêu phần tử của danh sách phải đạt điều kiện: tất cả, ít nhất một, không cái nào, đúng một.

```java 54
enum Quantifier {
    ALL,
    ANY,
    NONE,
    SINGLE
}
```

### `Expr.Ask`

Cần biết gì về mẫu viết trong biểu thức.

```java 62
enum Ask {
    /** Mẫu viết thẳng trong điều kiện, ví dụ {@code WHERE (a)-->(b)}. Không được đặt thêm biến mới. */
    PREDICATE,
    EXISTS,
    COUNT,
    /** {@code [(a)-->(b) | b.tên]} */
    LIST,
    /** {@code allShortestPaths((a)-[*]-(b))} viết như một giá trị. Cũng không được đặt thêm biến mới. */
    PATHS
}
```

### `Expr.Literal`

Một giá trị viết thẳng trong câu, ví dụ `'An'` hoặc `18`.

Không có nút con nên dùng `map` mặc định, trả về chính nó.

```java 74
record Literal(Object value) implements Expr {}
```

- **Dòng 74.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Variable`

Một biến, ví dụ `p`.

```java 77
record Variable(String name) implements Expr {}
```

- **Dòng 77.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.PropertyOf`

Một thuộc tính, ví dụ `p.tên`.

```java 80
record PropertyOf(Expr owner, String key) implements Expr {
```

- **Dòng 80.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.PropertyOf.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 81
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new PropertyOf(change.apply(owner), key);
}
```

- **Dòng 81.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Expr.Item`

Một phần tử của danh sách hoặc của Map, ví dụ `list[0]`.

```java 88
record Item(Expr list, Expr index) implements Expr {
```

- **Dòng 88.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Item.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 89
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Item(change.apply(list), change.apply(index));
}
```

### `Expr.Slice`

`from` và `to` có thể null.

```java 96
record Slice(Expr list, Expr from, Expr to) implements Expr {
```

- **Dòng 96.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Slice.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 97
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Slice(change.apply(list), optional(from, change), optional(to, change));
}
```

### `Expr.HasLabel`

Kiểm tra loại, ví dụ `p:người`.

```java 104
record HasLabel(Expr element, List<String> labels) implements Expr {
```

- **Dòng 104.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.HasLabel.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 105
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new HasLabel(change.apply(element), labels);
}
```

### `Expr.ListOf`

Một danh sách, ví dụ `[1, 2, 3]`.

```java 112
record ListOf(List<Expr> items) implements Expr {
```

- **Dòng 112.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.ListOf.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 113
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new ListOf(items.stream().map(change).toList());
}
```

- **Dòng 115.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác.

### `Expr.MapOf`

Một Map, ví dụ `{tên: 'An', tuổi: 18}`.

```java 120
record MapOf(Map<String, Expr> entries) implements Expr {
```

- **Dòng 120.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.MapOf.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 121
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new MapOf(Expr.map(entries, change));
}
```

### `Expr.Projection`

`n {.tên, .*, tổng: x}`

```java 128
record Projection(Expr owner, boolean all, List<String> keys, Map<String, Expr> entries) implements Expr {
```

- **Dòng 128.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Projection.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 129
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Projection(change.apply(owner), all, keys, Expr.map(entries, change));
}
```

### `Expr.UnaryOf`

Phép tính với một vế, ví dụ `NOT a` hoặc `a IS NULL`.

```java 136
record UnaryOf(Unary operator, Expr operand) implements Expr {
```

- **Dòng 136.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.UnaryOf.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 137
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new UnaryOf(operator, change.apply(operand));
}
```

### `Expr.BinaryOf`

Phép tính với hai vế, ví dụ `a + b` hoặc `a >= b`.

```java 144
record BinaryOf(Binary operator, Expr left, Expr right) implements Expr {
```

- **Dòng 144.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.BinaryOf.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 145
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new BinaryOf(operator, change.apply(left), change.apply(right));
}
```

### `Expr.Call`

Gọi hàm, tên viết thường. `count(*)` là hàm count không có đối số.

```java 152
record Call(String function, boolean distinct, List<Expr> arguments) implements Expr {
```

- **Dòng 152.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Call.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 153
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Call(function, distinct, arguments.stream().map(change).toList());
}
```

### `Expr.Case`

`subject` và `otherwise` có thể null.

```java 160
record Case(Expr subject, List<When> branches, Expr otherwise) implements Expr {
```

- **Dòng 160.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Case.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 161
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Case(
            optional(subject, change),
            branches.stream()
                    .map(when -> new When(change.apply(when.condition), change.apply(when.result)))
                    .toList(),
            optional(otherwise, change));
}
```

### `Expr.When`

Một nhánh `WHEN condition THEN result` của CASE.

```java 173
record When(Expr condition, Expr result) {}
```

### `Expr.Comprehension`

`[x IN list WHERE … | …]`, hai phần sau có thể null.

```java 176
record Comprehension(String variable, Expr list, Expr where, Expr result) implements Expr {
```

- **Dòng 176.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Comprehension.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 177
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Comprehension(variable, change.apply(list), optional(where, change), optional(result, change));
}
```

### `Expr.Quantified`

Xét cả danh sách, ví dụ `all(x IN list WHERE x > 0)`.

```java 184
record Quantified(Quantifier quantifier, String variable, Expr list, Expr where) implements Expr {
```

- **Dòng 184.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Quantified.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 185
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Quantified(quantifier, variable, change.apply(list), change.apply(where));
}
```

### `Expr.Reduce`

Gộp danh sách thành một giá trị, ví dụ `reduce(tổng = 0, x IN list | tổng + x)`.

```java 192
record Reduce(String total, Expr start, String variable, Expr list, Expr step) implements Expr {
```

- **Dòng 192.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Reduce.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 193
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Reduce(total, change.apply(start), variable, change.apply(list), change.apply(step));
}
```

### `Expr.Subquery`

Tìm mẫu ngay trong biểu thức. `where` và `result` có thể null.

Đi vào cả thuộc tính trong mẫu, phần `WHERE` và phần kết quả.

```java 200
record Subquery(Ask ask, List<Pattern> patterns, Expr where, Expr result) implements Expr {
```

- **Dòng 200.** `implements`: [`Expr`](#exprjava) (Cây cú pháp của một biểu thức).

### `Expr.Subquery.map`

*Làm theo lời hứa của [`Expr.map`](#exprmap). Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Expr.withNames`](#exprwithnames), [`ExprVariables.collect`](#exprvariablescollect).*

```java 201
@Override
public Expr map(UnaryOperator<Expr> change) {
    return new Subquery(
            ask,
            patterns.stream().map(pattern -> pattern.map(change)).toList(),
            optional(where, change),
            optional(result, change));
}
```

### `Expr.map (2)`

*Ai gọi: [`Expr.MapOf.map`](#exprmapofmap), [`Expr.Projection.map`](#exprprojectionmap), [`Pattern.map`](#patternmap).*

```java 211
static Map<String, Expr> map(Map<String, Expr> entries, UnaryOperator<Expr> change) {
    Map<String, Expr> changed = new LinkedHashMap<>();
    entries.forEach((key, value) -> changed.put(key, change.apply(value)));
    return changed;
}
```

- **Dòng 213.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `Expr.optional`

Phần không viết trong câu là null, nên phải hỏi trước khi đổi.

*Ai gọi: [`Expr.Slice.map`](#exprslicemap), [`Expr.Case.map`](#exprcasemap), [`Expr.Comprehension.map`](#exprcomprehensionmap), [`Expr.Subquery.map`](#exprsubquerymap).*

```java 217
private static Expr optional(Expr expr, UnaryOperator<Expr> change) {
    return expr == null ? null : change.apply(expr);
}
```

## `ExpressionParser.java`

*Lớp, 267 dòng, `query/cypher/syntax/ExpressionParser.java`.*

Đọc biểu thức. Mỗi hàm đọc một bậc phép tính, từ yếu nhất (`OR`) tới mạnh nhất (`.`, `[]`), và gọi hàm của bậc mạnh hơn cho từng vế. Các giá trị đứng riêng do `ValueParser` đọc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Expr.Binary`](#exprjava), [`Expr.BinaryOf`](#exprjava), [`Expr.Literal`](#exprjava), [`Expr.PropertyOf`](#exprjava), [`Expr.Unary`](#exprjava), [`Expr.UnaryOf`](#exprjava), [`Expr.Variable`](#exprjava).

### Khai báo

```java 19
final class ExpressionParser {
    private final TokenReader tokens;
    private final PatternParser patterns;
    private final ValueParser values;
```

- **Dòng 20.** `tokens`: [`TokenReader`](#tokenreaderjava). Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc.
- **Dòng 21.** `patterns`: [`PatternParser`](#patternparserjava). Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`.
- **Dòng 22.** `values`: [`ValueParser`](#valueparserjava). Đọc một giá trị đứng riêng: hằng số, biến, tham số, danh sách, CASE, lời gọi hàm, câu hỏi con.

### `ExpressionParser (tạo)`

*Ai gọi: [`CypherParser`](#cypherparser-tạo).*

```java 24
ExpressionParser(TokenReader tokens, Map<String, Object> parameters, CypherParser.FunctionCheck functions) {
    this.tokens = tokens;
    this.patterns = new PatternParser(tokens, this);
    this.values = new ValueParser(tokens, this, patterns, parameters, functions);
}
```

### `ExpressionParser.patterns`

Mẫu và biểu thức lồng vào nhau được, nên hai bên dùng chung một bộ đọc.

*Ai gọi: [`CypherParser`](#cypherparser-tạo).*

```java 31
PatternParser patterns() {
    return patterns;
}
```

### `ExpressionParser.expressions`

*Ai gọi: [`CypherParser.writingClause`](#cypherparserwritingclause), [`ValueParser.list`](#valueparserlist), [`ValueParser.call`](#valueparsercall).*

```java 37
List<Expr> expressions() {
    List<Expr> items = new ArrayList<>();
    do {
        items.add(expression());
    } while (tokens.accept(","));
    return items;
}
```

- **Dòng 41.** [`TokenReader.accept`](#tokenreaderaccept): Đúng từ này thì bước qua nó.

### `ExpressionParser.where`

- Trả về: null nếu không có WHERE

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting), [`CypherParser.match`](#cypherparsermatch), [`CypherParser.project`](#cypherparserproject), [`ValueParser.comprehension`](#valueparsercomprehension), [`ValueParser.patternList`](#valueparserpatternlist), [`ValueParser.subquery`](#valueparsersubquery).*

```java 46
Expr where() {
    return tokens.accept("WHERE") ? expression() : null;
}
```

### `ExpressionParser.expression`

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.forEach`](#cypherparserforeach), [`CypherParser.project`](#cypherparserproject), [`CypherParser.order`](#cypherparserorder), [`CypherParser.column`](#cypherparsercolumn), [`CypherParser.assignments`](#cypherparserassignments) và 12 chỗ khác.*

```java 50
Expr expression() {
    Expr left = exclusive();
    while (tokens.accept("OR")) {
        left = new BinaryOf(Binary.OR, left, exclusive());
    }
    return left;
}
```

### `ExpressionParser.exclusive`

XOR đúng khi đúng một trong hai vế đúng.

*Ai gọi: [`ExpressionParser.expression`](#expressionparserexpression).*

```java 58
private Expr exclusive() {
    Expr left = conjunction();
    while (tokens.accept("XOR")) {
        left = new BinaryOf(Binary.XOR, left, conjunction());
    }
    return left;
}
```

### `ExpressionParser.conjunction`

*Ai gọi: [`ExpressionParser.exclusive`](#expressionparserexclusive).*

```java 66
private Expr conjunction() {
    Expr left = negation();
    while (tokens.accept("AND")) {
        left = new BinaryOf(Binary.AND, left, negation());
    }
    return left;
}
```

### `ExpressionParser.negation`

*Ai gọi: [`ExpressionParser.conjunction`](#expressionparserconjunction).*

```java 74
private Expr negation() {
    return tokens.accept("NOT") ? new UnaryOf(Unary.NOT, negation()) : comparison();
}
```

- **Dòng 75.** [`ExpressionParser.comparison`](#expressionparsercomparison): So sánh viết liền nhau như `1 < x < 5` nghĩa là cả hai cùng đúng.

### `ExpressionParser.comparison`

So sánh viết liền nhau như `1 < x < 5` nghĩa là cả hai cùng đúng.

*Ai gọi: [`ExpressionParser.negation`](#expressionparsernegation).*

```java 79
private Expr comparison() {
    Expr left = test();
    Expr all = null;
    for (Binary operator = comparator(); operator != null; operator = comparator()) {
        Expr right = test();
        Expr one = new BinaryOf(operator, left, right);
        all = all == null ? one : new BinaryOf(Binary.AND, all, one);
        left = right;
    }
    return all == null ? left : all;
}
```

- **Dòng 86.** `left = right;`: `1 < x < 5` thành `1 < x AND x < 5`.

### `ExpressionParser.comparator`

*Ai gọi: [`ExpressionParser.comparison`](#expressionparsercomparison).*

```java 91
private Binary comparator() {
    if (tokens.accept("=")) {
        return Binary.EQ;
    }
    if (tokens.accept("<>")) {
        return Binary.NEQ;
    }
    if (tokens.accept("<=")) {
        return Binary.LTE;
    }
    if (tokens.accept(">=")) {
        return Binary.GTE;
    }
    if (tokens.accept("<")) {
        return Binary.LT;
    }
    if (tokens.accept(">")) {
        return Binary.GT;
    }
    if (tokens.peek().is("!")) {
        throw tokens.peek().wrong("trong Cypher, khác nhau viết là <>");
    }
    return null;
}
```

- **Dòng 110.** `if (tokens.peek().is("!")) {`: Người quen Java hay gõ `!=`.

### `ExpressionParser.test`

Một hàm của kiểu **phân tích đệ quy xuống** (*recursive descent*). Mỗi mức ưu tiên là một hàm: hàm này đọc các phép kiểm tra, và gọi `sum()` để đọc phần ràng buộc chặt hơn. Vì vậy `a + 1 IN list` được hiểu là `(a + 1) IN list`.

*Ai gọi: [`ExpressionParser.comparison`](#expressionparsercomparison).*

```java 116
private Expr test() {
    Expr left = sum();
    while (true) {
        if (tokens.accept("IN")) {
            left = new BinaryOf(Binary.IN, left, sum());
        } else if (tokens.accept("=~")) {
            left = new BinaryOf(Binary.REGEX, left, sum());
        } else if (tokens.accept("CONTAINS")) {
            left = new BinaryOf(Binary.CONTAINS, left, sum());
        } else if (tokens.accept("STARTS")) {
            tokens.expect("WITH");
            left = new BinaryOf(Binary.STARTS_WITH, left, sum());
        } else if (tokens.accept("ENDS")) {
            tokens.expect("WITH");
            left = new BinaryOf(Binary.ENDS_WITH, left, sum());
        } else if (tokens.accept("IS")) {
            Unary operator = tokens.accept("NOT") ? Unary.IS_NOT_NULL : Unary.IS_NULL;
            tokens.expect("NULL");
            left = new UnaryOf(operator, left);
        } else {
            return left;
        }
    }
}
```

- **Dòng 117.** `Expr left = sum();`: Đọc vế trái.
- **Dòng 119.** `if (tokens.accept("IN")) {`: `accept` là "nếu chữ tiếp theo đúng thì nhận và trả `true`". `expect` là "phải đúng, không thì báo lỗi".
- **Dòng 120.** `left = new BinaryOf(Binary.IN, left, sum());`: Vế trái mới là cả phép vừa đọc. Vòng lặp cho phép nối tiếp nhiều phép.
- **Dòng 126.** [`TokenReader.expect`](#tokenreaderexpect): Phải là từ này, không thì câu sai.
- **Dòng 132.** `accept("NOT") ? Unary.IS_NOT_NULL : Unary.IS_NULL`: `IS NULL` hoặc `IS NOT NULL`.

### `ExpressionParser.sum`

*Ai gọi: [`ExpressionParser.test`](#expressionparsertest).*

```java 141
private Expr sum() {
    Expr left = product();
    while (true) {
        if (tokens.accept("+")) {
            left = new BinaryOf(Binary.ADD, left, product());
        } else if (tokens.accept("-")) {
            left = new BinaryOf(Binary.SUBTRACT, left, product());
        } else {
            return left;
        }
    }
}
```

### `ExpressionParser.product`

Giống [`ExpressionParser.test`](#expressionparsertest), cho nhân, chia và chia lấy dư. Gọi `power()` vì lũy thừa chặt hơn.

*Ai gọi: [`ExpressionParser.sum`](#expressionparsersum).*

```java 154
private Expr product() {
    Expr left = power();
    while (true) {
        if (tokens.accept("*")) {
            left = new BinaryOf(Binary.MULTIPLY, left, power());
        } else if (tokens.accept("/")) {
            left = new BinaryOf(Binary.DIVIDE, left, power());
        } else if (tokens.accept("%")) {
            left = new BinaryOf(Binary.MODULO, left, power());
        } else {
            return left;
        }
    }
}
```

- **Dòng 163.** `} else {`: Gặp thứ không phải của mức này thì trả về cho mức trên lo.

### `ExpressionParser.power`

*Ai gọi: [`ExpressionParser.product`](#expressionparserproduct).*

```java 169
private Expr power() {
    Expr left = signed();
    while (tokens.accept("^")) {
        left = new BinaryOf(Binary.POWER, left, signed());
    }
    return left;
}
```

### `ExpressionParser.signed`

*Ai gọi: [`ExpressionParser.power`](#expressionparserpower).*

```java 177
private Expr signed() {
    if (tokens.accept("+")) {
        return signed();
    }
    if (!tokens.accept("-")) {
        return postfix();
    }
    // Số nguyên nhỏ nhất không viết được bằng cách đổi dấu một số dương.
    if (tokens.peek().text().equals("9223372036854775808")) {
        tokens.skip();
        return new Literal(Long.MIN_VALUE);
    }
    return new UnaryOf(Unary.NEGATE, signed());
}
```

- **Dòng 186.** [`TokenReader.skip`](#tokenreaderskip): Bỏ qua từ đang đứng.
- **Dòng 187.** `return new Literal(Long.MIN_VALUE);`: Số nhỏ nhất của `long` là -9223372036854775808, mà số dương tương ứng lại không tồn tại. Phải xử lý riêng.

### `ExpressionParser.postfix`

Những thứ đứng **sau** một giá trị: `.ten`, `[0]`, `[1..3]`, `:nguoi`, `{.ten}`. Lặp để viết nối nhau được, ví dụ `nodes(p)[0].ten`.
Những thứ viết **sau** một giá trị: `.tên`, `[0]`, `[1..3]`, `:Loại`, `{…}`.

*Ai gọi: [`ExpressionParser.signed`](#expressionparsersigned).*

```java 192
private Expr postfix() {
    Expr value = values.value();
    while (true) {
        if (tokens.accept(".")) {
            value = new PropertyOf(value, tokens.name("tên thuộc tính"));
        } else if (tokens.accept("[")) {
            Expr from = tokens.peek().is("..") ? null : expression();
            if (tokens.accept("..")) {
                value = new Expr.Slice(value, from, tokens.peek().is("]") ? null : expression());
            } else {
                value = new Expr.Item(value, from);
            }
            tokens.expect("]");
        } else if (tokens.peek().is(":") && value instanceof Variable) {
            value = new Expr.HasLabel(value, patterns.labels());
        } else if (tokens.peek().is("{") && value instanceof Variable) {
            value = projection(value);
        } else {
            return value;
        }
    }
}
```

- **Dòng 198.** `Expr from = tokens.peek().is("..") ? null : expression();`: `[..3]` không có đầu trái.
- **Dòng 200.** `new Expr.Slice(value, from`: Có `..` là lấy một đoạn, không có là lấy một phần tử.
- **Dòng 205.** `peek().is(":") && value instanceof Variable`: `n:người` chỉ có nghĩa khi bên trái là một biến.

### `ExpressionParser.projection`

`n {.tên, .tuổi, bạn: count(m)}`: lấy vài thuộc tính của `n` thành một bảng tra.

*Ai gọi: [`ExpressionParser.postfix`](#expressionparserpostfix).*

```java 215
private Expr projection(Expr owner) {
    tokens.expect("{");
    boolean all = false;
    List<String> keys = new ArrayList<>();
    Map<String, Expr> entries = new LinkedHashMap<>();
    if (!tokens.peek().is("}")) {
        do {
            if (tokens.accept(".")) {
                if (tokens.accept("*")) {
                    all = true;
                } else {
                    keys.add(tokens.name("tên thuộc tính"));
                }
            } else {
                String key = tokens.name("tên");
                entries.put(key, tokens.accept(":") ? expression() : new Variable(key));
            }
        } while (tokens.accept(","));
    }
    tokens.expect("}");
    return new Expr.Projection(owner, all, keys, entries);
}
```

- **Dòng 223.** `if (tokens.accept("*")) {`: `.*` là lấy hết.
- **Dòng 230.** `accept(":") ? expression() : new Variable(key)`: Chỉ viết `bạn` thì hiểu là `bạn: bạn`.

### `ExpressionParser.target`

Thứ đứng bên trái dấu = trong SET, hoặc đứng sau REMOVE.

*Ai gọi: [`CypherParser.assignments`](#cypherparserassignments), [`CypherParser.removals`](#cypherparserremovals).*

```java 239
Expr target() {
    Expr target = values.value();
    while (tokens.accept(".")) {
        target = new PropertyOf(target, tokens.name("tên thuộc tính"));
    }
    if (tokens.peek().is(":")) {
        throw tokens.peek().wrong("không đổi được loại của đỉnh hay cạnh đã có");
    }
    return target;
}
```

- **Dòng 244.** `if (tokens.peek().is(":")) {`: `SET n:loai` là cú pháp đúng của Cypher, nhưng ở đây mỗi đỉnh chỉ có một loại cố định.

### `ExpressionParser.entries`

Các cặp tên và giá trị trong ngoặc nhọn.

*Ai gọi: [`PatternParser.node`](#patternparsernode), [`PatternParser.edge`](#patternparseredge), [`ValueParser.value`](#valueparservalue).*

```java 251
Map<String, Expr> entries() {
    Map<String, Expr> entries = new LinkedHashMap<>();
    tokens.expect("{");
    if (!tokens.peek().is("}")) {
        do {
            Token key = tokens.peek();
            String name = tokens.name("tên thuộc tính");
            tokens.expect(":");
            if (entries.put(name, expression()) != null) {
                throw key.wrong("'%s' được viết hai lần", name);
            }
        } while (tokens.accept(","));
    }
    tokens.expect("}");
    return entries;
}
```

- **Dòng 259.** `entries.put(name, expression()) != null`: `put` trả giá trị **cũ**. Khác `null` là tên đã có, tức viết hai lần.

## `ExprText.java`

*Lớp, 123 dòng, `query/cypher/syntax/ExprText.java`.*

Viết cây cú pháp trở lại thành chữ, để người xem biết mỗi bước ứng với phần nào của câu.

Chiều ngược của bộ đọc: từ cây viết lại thành chữ. Dùng khi vẽ kế hoạch, để người xem biết mỗi bước là phần nào của câu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava), [`CypherValues`](gia-tri.md#cyphervaluesjava).

### Khai báo

```java 11
public final class ExprText {
    private static final Map<Expr.Binary, String> SIGNS = Map.ofEntries(
            Map.entry(Expr.Binary.EQ, "="),
            Map.entry(Expr.Binary.NEQ, "<>"),
            Map.entry(Expr.Binary.LT, "<"),
            Map.entry(Expr.Binary.LTE, "<="),
            Map.entry(Expr.Binary.GT, ">"),
            Map.entry(Expr.Binary.GTE, ">="),
            Map.entry(Expr.Binary.REGEX, "=~"),
            Map.entry(Expr.Binary.ADD, "+"),
            Map.entry(Expr.Binary.SUBTRACT, "-"),
            Map.entry(Expr.Binary.MULTIPLY, "*"),
            Map.entry(Expr.Binary.DIVIDE, "/"),
            Map.entry(Expr.Binary.MODULO, "%"),
            Map.entry(Expr.Binary.POWER, "^"));

    private ExprText() {}
```

- **Dòng 12.** `SIGNS`: bảng tra từ khóa ra giá trị.
- **Dòng 13.** `entry` của `Map`: một cặp khóa và giá trị.

### `ExprText.of`

*Ai gọi: [`PlanDraft.describe`](ke-hoach.md#plandraftdescribe), [`ShortestPlanner.describe`](ke-hoach.md#shortestplannerdescribe), [`ProjectionBuilder.addSteps`](chay.md#projectionbuilderaddsteps), [`ProjectionBuilder.addSortStep`](chay.md#projectionbuilderaddsortstep), [`ReadClauseBuilder.buildUnwind`](chay.md#readclausebuilderbuildunwind), [`WriteClauseBuilder.targetOf`](chay.md#writeclausebuildertargetof) và 5 chỗ khác.*

```java 29
public static String of(Expr expr) {
    return switch (expr) {
        case Expr.Literal(Object value) -> value == null ? "null" : CypherValues.describe(value);
        case Expr.Variable(String name) -> Pattern.named(name) ? name : "";
        case Expr.PropertyOf(Expr owner, String key) -> of(owner) + "." + key;
        case Expr.Item(Expr list, Expr index) -> of(list) + "[" + of(index) + "]";
        case Expr.Slice slice ->
            of(slice.list()) + "[" + optional(slice.from()) + ".." + optional(slice.to()) + "]";
        case Expr.HasLabel(Expr element, List<String> labels) -> of(element) + ":" + String.join("|", labels);
        case Expr.ListOf(List<Expr> items) -> "[" + all(items) + "]";
        case Expr.MapOf(Map<String, Expr> entries) -> entries(entries);
        case Expr.Projection projection -> of(projection.owner()) + " {…}";
        case Expr.UnaryOf(Expr.Unary operator, Expr operand) ->
            switch (operator) {
                case NOT -> "NOT " + inside(operand);
                case NEGATE -> "-" + inside(operand);
                case IS_NULL -> inside(operand) + " IS NULL";
                case IS_NOT_NULL -> inside(operand) + " IS NOT NULL";
            };
        case Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right) ->
            inside(left) + " "
                    + SIGNS.getOrDefault(operator, operator.name().replace('_', ' ')) + " " + inside(right);
        case Expr.Call call ->
            call.function() + "(" + (call.distinct() ? "DISTINCT " : "")
                    + (call.function().equals("count") && call.arguments().isEmpty() ? "*" : all(call.arguments()))
                    + ")";
        case Expr.Case _ -> "CASE … END";
        case Expr.Comprehension each -> "[" + each.variable() + " IN " + of(each.list()) + " …]";
        case Expr.Quantified each ->
            each.quantifier().name().toLowerCase(Locale.ROOT) + "(" + each.variable() + " IN " + of(each.list())
                    + " …)";
        case Expr.Reduce _ -> "reduce(…)";
        case Expr.Subquery subquery ->
            subquery.ask() + " { "
                    + subquery.patterns().stream().map(ExprText::of).collect(Collectors.joining(", ")) + " }";
    };
}
```

- **Dòng 30.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 31.** [`CypherValues.describe`](gia-tri.md#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.
- **Dòng 37.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 50.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 58.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 63.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `ExprText.inside`

*Ai gọi: [`ExprText.of`](#exprtextof).*

```java 67
private static String inside(Expr expr) {
    return expr instanceof Expr.BinaryOf ? "(" + of(expr) + ")" : of(expr);
}
```

- **Dòng 68.** Thêm ngoặc cho chắc, thừa còn hơn hiểu sai.

### `ExprText.optional`

*Ai gọi: [`ExprText.of`](#exprtextof).*

```java 71
private static String optional(Expr expr) {
    return expr == null ? "" : of(expr);
}
```

### `ExprText.all`

*Ai gọi: [`ExprText.of`](#exprtextof).*

```java 75
private static String all(List<Expr> items) {
    return items.stream().map(ExprText::of).collect(Collectors.joining(", "));
}
```

### `ExprText.entries`

*Ai gọi: [`ExprText.of`](#exprtextof).*

```java 79
private static String entries(Map<String, Expr> entries) {
    return entries.entrySet().stream()
            .map(entry -> entry.getKey() + ": " + of(entry.getValue()))
            .collect(Collectors.joining(", ", "{", "}"));
}
```

- **Dòng 80.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

### `ExprText.of (2)`

*Ai gọi: [`ProjectionBuilder.addShapeStep`](chay.md#projectionbuilderaddshapestep).*

```java 85
public static String of(List<Clause.Column> columns) {
    return columns.stream().map(Clause.Column::name).collect(Collectors.joining(", "));
}
```

### `ExprText.of (3)`

*Ai gọi: [`WriteClauseBuilder.textOf`](chay.md#writeclausebuildertextof), [`ExprText.of`](#exprtextof).*

```java 89
public static String of(Pattern pattern) {
    StringBuilder text = new StringBuilder(of(pattern.nodes().getFirst()));
    for (int i = 0; i < pattern.edges().size(); i++) {
        text.append(of(pattern.edges().get(i))).append(of(pattern.nodes().get(i + 1)));
    }
    return text.toString();
}
```

- **Dòng 92.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `ExprText.of (4)`

*Ai gọi: [`Hop.text`](ke-hoach.md#hoptext), [`SearchStart.text`](ke-hoach.md#searchstarttext), [`ExprText.of`](#exprtextof-3).*

```java 97
public static String of(Pattern.Node node) {
    return "(" + name(node.variable()) + labels(node.labels()) + ")";
}
```

### `ExprText.of (5)`

*Ai gọi: [`Hop.text`](ke-hoach.md#hoptext), [`PlanAdvisor.adviseUnlimitedWalk`](ke-hoach.md#planadvisoradviseunlimitedwalk), [`SearchStart.text`](ke-hoach.md#searchstarttext), [`ExprText.of`](#exprtextof-3).*

```java 101
public static String of(Pattern.Edge edge) {
    String inside = name(edge.variable()) + labels(edge.labels()) + steps(edge);
    return (edge.direction() == Direction.IN ? "<-" : "-")
            + (inside.isEmpty() ? "" : "[" + inside + "]")
            + (edge.direction() == Direction.OUT ? "->" : "-");
}
```

### `ExprText.steps`

*Ai gọi: [`ExprText.of`](#exprtextof-5).*

```java 108
private static String steps(Pattern.Edge edge) {
    if (!edge.many()) {
        return "";
    }
    String most = edge.most() == Long.MAX_VALUE ? "" : String.valueOf(edge.most());
    return "*" + edge.least() + ".." + most;
}
```

### `ExprText.labels`

*Ai gọi: [`ExprText.of`](#exprtextof-4), [`ExprText.of`](#exprtextof-5).*

```java 116
private static String labels(List<String> labels) {
    return labels.isEmpty() ? "" : ":" + String.join("|", labels);
}
```

### `ExprText.name`

*Ai gọi: [`IndexAdvisor.advise`](ke-hoach.md#indexadvisoradvise), [`ExprText.of`](#exprtextof-4), [`ExprText.of`](#exprtextof-5).*

```java 120
public static String name(String variable) {
    return Pattern.named(variable) ? variable : "";
}
```

## `ExprVariables.java`

*Lớp, 61 dòng, `query/cypher/syntax/ExprVariables.java`.*

Tìm xem một biểu thức cần những biến nào, để biết lúc nào thì tính được nó.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `Set` (tập hợp không trùng).

### Khai báo

```java 7
public final class ExprVariables {
    private ExprVariables() {}
```

### `ExprVariables.of`

Mọi tên biến mà biểu thức này lấy từ bên ngoài. Mẫu nằm trong biểu thức thì kể cả những biến chỉ có trong mẫu đó.

*Ai gọi: [`Aggregation`](chay.md#aggregation-tạo), [`AccessPathEstimator.constant`](ke-hoach.md#accesspathestimatorconstant), [`PlanAdvisor.adviseDisconnected`](ke-hoach.md#planadvisoradvisedisconnected), [`PlanDraft.takeConditionsAbout`](ke-hoach.md#plandrafttakeconditionsabout), [`PlanDraft.ready`](ke-hoach.md#plandraftready), [`ShortestPlanner.conditionOfEach`](ke-hoach.md#shortestplannerconditionofeach) và 4 chỗ khác.*

```java 13
public static Set<String> of(Expr expr) {
    Set<String> found = new HashSet<>();
    collect(expr, Set.of(), found);
    return found;
}
```

- **Dòng 15.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `ExprVariables.collect`

Gom tên biến mà biểu thức lấy từ ngoài. [`Planner`](ke-hoach.md#plannerjava) dùng để biết điều kiện nào đã đủ biến để kiểm.

*Ai gọi: [`ExprVariables.of`](#exprvariablesof).*

```java 19
private static void collect(Expr expr, Set<String> inner, Set<String> found) {
    switch (expr) {
        case null -> {}
        case Expr.Variable(String name) -> {
            if (!inner.contains(name)) {
                found.add(name);
            }
        }
        case Expr.Comprehension each -> {
            collect(each.list(), inner, found);
            collect(each.where(), with(inner, each.variable()), found);
            collect(each.result(), with(inner, each.variable()), found);
        }
        case Expr.Quantified each -> {
            collect(each.list(), inner, found);
            collect(each.where(), with(inner, each.variable()), found);
        }
        case Expr.Reduce reduce -> {
            collect(reduce.start(), inner, found);
            collect(reduce.list(), inner, found);
            collect(reduce.step(), with(with(inner, reduce.total()), reduce.variable()), found);
        }
        default -> {
            if (expr instanceof Expr.Subquery subquery) {
                subquery.patterns().forEach(pattern -> {
                    pattern.nodes().forEach(node -> collect(new Expr.Variable(node.variable()), inner, found));
                    pattern.edges().forEach(edge -> collect(new Expr.Variable(edge.variable()), inner, found));
                });
            }
            expr.map(child -> {
                collect(child, inner, found);
                return child;
            });
        }
    }
}
```

- **Dòng 23.** `if (!inner.contains(name)) {`: Biến khai báo bên trong biểu thức thì không tính.
- **Dòng 43.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 48.** [`Expr.map`](#exprmap): Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

### `ExprVariables.with`

*Ai gọi: [`ExprVariables.collect`](#exprvariablescollect).*

```java 56
private static Set<String> with(Set<String> names, String name) {
    Set<String> more = new HashSet<>(names);
    more.add(name);
    return more;
}
```

## `Pattern.java`

*Record, 72 dòng, `query/cypher/syntax/Pattern.java`.*

Một mẫu đường đi: `nodes[0] edges[0] nodes[1] edges[1] nodes[2]…`

- `variable`: tên của cả đường đi, hoặc null

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `UnaryOperator` (vào và ra cùng kiểu).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava).

### Khai báo

```java 13
public record Pattern(String variable, List<Node> nodes, List<Edge> edges, Choice choice) {
```

### `Pattern.Choice`

Lấy những đường nào trong các đường khớp mẫu.

```java 15
public enum Choice {
    EVERY,
    SHORTEST,
    ALL_SHORTEST
}
```

### `Pattern.Node`

Một đỉnh trong mẫu, ví dụ `(p:người {tên: 'An'})`.

```java 25
public record Node(String variable, List<String> labels, Map<String, Expr> properties) {}
```

### `Pattern.Edge`

- `direction`: chiều nhìn từ trái sang phải
- `least`: cùng với `most` là số bước của mẫu nhiều bước như `*1..3`; cạnh thường thì `many` là false
- `start`: cùng với `end` là chỗ của cạnh trong câu, kể cả hai đầu mũi tên

```java 33
public record Edge(
        String variable,
        List<String> labels,
        Map<String, Expr> properties,
        Direction direction,
        boolean many,
        long least,
        long most,
        int start,
        int end) {}
```

- **Dòng 41.** `int start,`: Vị trí của cạnh trong câu gốc. [`CypherSchemaCheck`](#cypherschemacheckjava) cần để sửa mũi tên ngay trên chữ.

### `Pattern.hidden`

*Ai gọi: [`Aggregation`](chay.md#aggregation-tạo), [`ProjectionBuilder.sortColumnsOf`](chay.md#projectionbuildersortcolumnsof), [`PatternParser.hiddenName`](#patternparserhiddenname).*

```java 44
public static String hidden(Object name) {
    return HIDDEN + name;
}
```

### `Pattern.named`

*Ai gọi: [`SemanticChecker.verifySubquery`](#semanticcheckerverifysubquery), [`PlanDraft.describe`](ke-hoach.md#plandraftdescribe), [`ProjectionBuilder.columnsOf`](chay.md#projectionbuildercolumnsof), [`ExprText.of`](#exprtextof), [`ExprText.name`](#exprtextname).*

```java 48
public static boolean named(String variable) {
    return !variable.startsWith(HIDDEN);
}
```

### `Pattern.map`

*Ai gọi: [`Expr.Subquery.map`](#exprsubquerymap).*

```java 52
Pattern map(UnaryOperator<Expr> change) {
    return new Pattern(
            variable,
            nodes.stream()
                    .map(n -> new Node(n.variable, n.labels, Expr.map(n.properties, change)))
                    .toList(),
            edges.stream()
                    .map(e -> new Edge(
                            e.variable,
                            e.labels,
                            Expr.map(e.properties, change),
                            e.direction,
                            e.many,
                            e.least,
                            e.most,
                            e.start,
                            e.end))
                    .toList(),
            choice);
}
```

### `Pattern.HIDDEN`

```java 22
private static final String HIDDEN = "\0";
```

- **Dòng 22.** `private static final String HIDDEN = "\0";`: Ký tự số 0 không ai gõ được vào tên biến, nên tên ẩn không bao giờ trùng tên thật.

## `PatternParser.java`

*Lớp, 191 dòng, `query/cypher/syntax/PatternParser.java`.*

Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `BitSet` (dãy bit, nhớ "có/không" cho hàng triệu số mà rất ít bộ nhớ), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Direction`](../graphdata/kieu.md#directionjava), [`Pattern.Choice`](#patternjava), [`Token.Kind`](#tokenjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 13
final class PatternParser {
    private final TokenReader tokens;
    private final ExpressionParser expressions;

    /**
     * Những chỗ đã đọc thử và không phải mẫu. Không nhớ thì mỗi lớp ngoặc lồng nhau lại bắt đọc gấp đôi: 40 lớp là chạy
     * hàng giờ.
     */
    private final BitSet notPatterns = new BitSet();

    /** Đã đặt bao nhiêu tên ẩn. */
    private int hidden;

    PatternParser(TokenReader tokens, ExpressionParser expressions) {
        this.tokens = tokens;
        this.expressions = expressions;
    }
```

- **Dòng 14.** `tokens`: [`TokenReader`](#tokenreaderjava). Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc.
- **Dòng 15.** `expressions`: [`ExpressionParser`](#expressionparserjava). Đọc biểu thức.
- **Dòng 21.** `private final BitSet notPatterns = new BitSet();`: `BitSet` là dãy bật tắt rất gọn, đánh theo vị trí. Kỹ thuật nhớ kết quả để khỏi làm lại có tên *memoization*.
- **Dòng 24.** `private int hidden;`: Bộ đếm để đặt tên cho đỉnh, cạnh mà người viết không đặt tên.

### `PatternParser.hiddenName`

Tên cho đỉnh, cạnh, đường đi mà người viết không đặt tên.

*Ai gọi: [`PatternParser.node`](#patternparsernode), [`PatternParser.edge`](#patternparseredge), [`ValueParser.paths`](#valueparserpaths).*

```java 32
String hiddenName() {
    return Pattern.hidden(hidden++);
}
```

- **Dòng 33.** `Pattern.hidden(hidden++)`: `()` không có tên thì cho một tên ẩn. Mọi chỗ phía sau xử lý như nhau.

### `PatternParser.patterns`

*Ai gọi: [`CypherParser.create`](#cypherparsercreate), [`CypherParser.match`](#cypherparsermatch), [`ValueParser.subquery`](#valueparsersubquery).*

```java 38
List<Pattern> patterns() {
    List<Pattern> patterns = new ArrayList<>();
    do {
        patterns.add(pattern());
    } while (tokens.accept(","));
    return patterns;
}
```

- **Dòng 42.** [`TokenReader.accept`](#tokenreaderaccept): Đúng từ này thì bước qua nó.

### `PatternParser.pattern`

*Ai gọi: [`CypherParser.merge`](#cypherparsermerge), [`PatternParser.patterns`](#patternparserpatterns), [`PatternParser.tryPattern`](#patternparsertrypattern), [`ValueParser.paths`](#valueparserpaths).*

```java 46
Pattern pattern() {
    String name = null;
    if (tokens.peek().name() && tokens.next(1).is("=")) {
        name = tokens.variable();
        tokens.expect("=");
    }
    Token start = tokens.peek();
    Choice choice = choice();
    if (choice != Choice.EVERY) {
        tokens.expect("(");
    }
    List<Pattern.Node> nodes = new ArrayList<>();
    List<Pattern.Edge> edges = new ArrayList<>();
    nodes.add(node());
    while (tokens.peek().is("<") || tokens.peek().is("-")) {
        edges.add(edge());
        nodes.add(node());
    }
    if (choice != Choice.EVERY) {
        tokens.expect(")");
        checkTwoEnds(start, edges);
    }
    return new Pattern(name, nodes, edges, choice);
}
```

- **Dòng 48.** [`Token.is`](#tokenis): Có phải từ khóa hoặc dấu này không.
- **Dòng 50.** [`TokenReader.expect`](#tokenreaderexpect): Phải là từ này, không thì câu sai.

### `PatternParser.choice`

*Ai gọi: [`PatternParser.pattern`](#patternparserpattern).*

```java 71
private Choice choice() {
    if (tokens.accept("shortestPath")) {
        return Choice.SHORTEST;
    }
    return tokens.accept("allShortestPaths") ? Choice.ALL_SHORTEST : Choice.EVERY;
}
```

- **Dòng 71.** `private Choice choice() {`: Đọc được cả hai dạng đường ngắn nhất ngay trong lệnh `MATCH`.

### `PatternParser.checkTwoEnds`

*Ai gọi: [`PatternParser.pattern`](#patternparserpattern).*

```java 78
private static void checkTwoEnds(Token start, List<Pattern.Edge> edges) {
    boolean oneWalk =
            edges.size() == 1 && edges.getFirst().many() && edges.getFirst().least() <= 1;
    if (!oneWalk) {
        throw start.wrong(
                "%s cần đúng hai đỉnh và một mẫu nhiều bước, ví dụ %s((a)-[*..5]-(b))", start.text(), start.text());
    }
}
```

### `PatternParser.node`

*Ai gọi: [`PatternParser.pattern`](#patternparserpattern).*

```java 87
private Pattern.Node node() {
    tokens.expect("(");
    String variable = tokens.peek().name() ? tokens.variable() : hiddenName();
    Pattern.Node node =
            new Pattern.Node(variable, labels(), tokens.peek().is("{") ? expressions.entries() : Map.of());
    if (tokens.peek().is("WHERE")) {
        throw tokens.peek().wrong("hãy viết WHERE ở sau cả mẫu, không viết trong ngoặc");
    }
    tokens.expect(")");
    return node;
}
```

- **Dòng 89.** [`PatternParser.hiddenName`](#patternparserhiddenname): Tên cho đỉnh, cạnh, đường đi mà người viết không đặt tên.
- **Dòng 91.** [`ExpressionParser.entries`](#expressionparserentries): Các cặp tên và giá trị trong ngoặc nhọn. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `PatternParser.labels`

*Ai gọi: [`ExpressionParser.postfix`](#expressionparserpostfix), [`PatternParser.node`](#patternparsernode), [`PatternParser.edge`](#patternparseredge).*

```java 99
List<String> labels() {
    List<String> labels = new ArrayList<>();
    if (!tokens.accept(":")) {
        return labels;
    }
    do {
        tokens.accept(":");
        labels.add(tokens.name("tên loại"));
    } while (tokens.accept("|"));
    if (tokens.peek().is(":") || tokens.peek().is("&")) {
        throw tokens.peek().wrong("mỗi đỉnh, mỗi cạnh chỉ có một loại; muốn tìm nhiều loại thì viết :A|B");
    }
    return labels;
}
```

- **Dòng 101.** `if (!tokens.accept(":")) {`: Không viết loại nghĩa là loại nào cũng được.
- **Dòng 105.** `accept(":");`: Cho phép cả `:A|B` lẫn `:A|:B`, vì nhiều người quen viết kiểu cũ.

### `PatternParser.edge`

*Ai gọi: [`PatternParser.pattern`](#patternparserpattern).*

```java 114
private Pattern.Edge edge() {
    int start = tokens.peek().start();
    boolean in = tokens.accept("<");
    tokens.expect("-");
    String variable = hiddenName();
    List<String> labels = List.of();
    Steps steps = Steps.ONE;
    Map<String, Expr> properties = Map.of();
    if (tokens.accept("[")) {
        if (tokens.peek().name()) {
            variable = tokens.variable();
        }
        labels = labels();
        steps = steps();
        if (tokens.peek().is("{")) {
            properties = expressions.entries();
        }
        tokens.expect("]");
    }
    tokens.expect("-");
    boolean out = tokens.accept(">");
    int end = tokens.previous().end();
    return new Pattern.Edge(
            variable, labels, properties, direction(in, out), steps.many, steps.least, steps.most, start, end);
}
```

- **Dòng 116.** `boolean in = tokens.accept("<");`: Đọc từ trái sang: `<`, `-`, phần trong ngoặc, `-`, `>`.
- **Dòng 137.** [`PatternParser.direction`](#patternparserdirection): Không vẽ mũi tên, hoặc vẽ cả hai đầu, nghĩa là chiều nào cũng được.

### `PatternParser.direction`

Không vẽ mũi tên, hoặc vẽ cả hai đầu, nghĩa là chiều nào cũng được.

*Ai gọi: [`PatternParser.edge`](#patternparseredge).*

```java 141
private static Direction direction(boolean in, boolean out) {
    if (in == out) {
        return Direction.BOTH;
    }
    return in ? Direction.IN : Direction.OUT;
}
```

- **Dòng 141.** Có cả hai mũi tên hoặc không có mũi tên nào đều là hai chiều.

### `PatternParser.Steps`

Số bước của một cạnh, ví dụ `*`, `*3`, `*..5`, `*1..3`.

```java 149
private record Steps(boolean many, long least, long most) {
    static final Steps ONE = new Steps(false, 1, 1);
}
```

### `PatternParser.steps`

*Ai gọi: [`PatternParser.edge`](#patternparseredge).*

```java 153
private Steps steps() {
    if (!tokens.accept("*")) {
        return Steps.ONE;
    }
    Token first = tokens.peek();
    long least = 1;
    long most = Long.MAX_VALUE;
    if (first.kind() == Kind.INTEGER) {
        least = tokens.integer();
        most = least;
    }
    if (tokens.accept("..")) {
        most = tokens.peek().kind() == Kind.INTEGER ? tokens.integer() : Long.MAX_VALUE;
    }
    if (least > most) {
        throw first.wrong("số bước tối thiểu lớn hơn số bước tối đa");
    }
    return new Steps(true, least, most);
}
```

- **Dòng 159.** `most = Long.MAX_VALUE;`: `*` không ghi số là không giới hạn.

### `PatternParser.tryPattern`

Đọc thử một mẫu có ít nhất một cạnh. Không phải mẫu thì quay lại chỗ cũ và trả về null.

Gặp `(` thì chưa biết là mẫu `(a)-->(b)` hay phép tính `(1 + 2)`. Đọc thử theo cách thứ nhất, không được thì quay lại. Tên kỹ thuật: *backtracking*.

*Ai gọi: [`ValueParser.parenthesis`](#valueparserparenthesis), [`ValueParser.list`](#valueparserlist), [`ValueParser.exists`](#valueparserexists).*

```java 174
Pattern tryPattern() {
    int start = tokens.position();
    if (notPatterns.get(start)) {
        return null;
    }
    try {
        Pattern pattern = pattern();
        if (!pattern.edges().isEmpty()) {
            return pattern;
        }
    } catch (DomainException e) {
        // Không phải mẫu. Đọc lại theo cách khác, sai thật thì lần đọc đó sẽ báo lỗi.
    }
    tokens.backTo(start);
    notPatterns.set(start);
    return null;
}
```

- **Dòng 175.** [`TokenReader.position`](#tokenreaderposition): Chỗ đang đọc, để đọc thử không được thì quay lại.
- **Dòng 188.** `set` của `BitSet`: đánh dấu số này là "có".

## `Procedure.java`

*Enum, 58 dòng, `query/cypher/syntax/Procedure.java`.*

Những thủ tục có sẵn, gọi bằng `CALL tên()`. Mỗi thủ tục cho ra một cột, mỗi dòng một tên.

`enum` mang theo hàm: mỗi thủ tục tự biết lấy danh sách tên ở đâu trong schema.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Hàm truyền như giá trị: `Function` (một vào, một ra).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 15
public enum Procedure {
    LABELS("db.labels", "label", schema -> schema.vertexLabels().stream().map(VertexLabel::name)),
    TYPES(
            "db.relationshipTypes",
            "relationshipType",
            schema -> schema.edgeLabels().stream().map(EdgeLabel::name)),
    PROPERTIES(
            "db.propertyKeys",
            "propertyKey",
            schema -> schema.properties().stream().map(PropertyKey::name));

    private final String title;
    private final String column;
    private final Function<Schema, Stream<String>> names;

    Procedure(String title, String column, Function<Schema, Stream<String>> names) {
        this.title = title;
        this.column = column;
        this.names = names;
    }
```

- **Dòng 16.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 20.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 28.** `names`: một vào, một ra.

### `Procedure.title`

*Ai gọi: [`Procedure.titles`](#proceduretitles).*

```java 36
String title() {
    return title;
}
```

### `Procedure.column`

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting).*

```java 40
String column() {
    return column;
}
```

### `Procedure.names`

*Ai gọi: [`ReadClauseBuilder.listNames`](chay.md#readclausebuilderlistnames).*

```java 44
public List<String> names(Schema schema) {
    return names.apply(schema).toList();
}
```

### `Procedure.titles`

Tên mọi thủ tục, để liệt kê trong câu báo lỗi.

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting).*

```java 49
static String titles() {
    return Arrays.stream(values()).map(Procedure::title).collect(Collectors.joining(", "));
}
```

- **Dòng 50.** `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền.

### `Procedure.find`

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting).*

```java 53
static Optional<Procedure> find(String title) {
    return Arrays.stream(values())
            .filter(procedure -> procedure.title.equalsIgnoreCase(title))
            .findFirst();
}
```

- **Dòng 55.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.
- **Dòng 56.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

## `Token.java`

*Record, 225 dòng, `query/cypher/syntax/Token.java`.*

Một từ hoặc một dấu trong câu, kèm vị trí để báo lỗi.

Bước đầu tiên khi máy đọc một câu: cắt chữ thành **từ**. Tên gọi: *lexer* hay *tokenizer*.

```text
MATCH (a:nguoi) WHERE a.tuoi >= 18
→ MATCH  (  a  :  nguoi  )  WHERE  a  .  tuoi  >=  18  hết câu
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 10
public record Token(Kind kind, String text, int start, int end, int line, int column) {
```

### `Token.Kind`

```java 11
enum Kind {
    WORD,
    /** Tên viết trong dấu `…`, không bao giờ là từ khóa. */
    QUOTED,
    STRING,
    INTEGER,
    REAL,
    SYMBOL,
    END
}
```

### `Token.is`

Có phải từ khóa hoặc dấu này không. Từ khóa viết hoa hay thường đều được.

*Ai gọi: [`CypherParser.checkEnd`](#cypherparsercheckend), [`CypherParser.part`](#cypherparserpart), [`CypherParser.clause`](#cypherparserclause), [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.create`](#cypherparsercreate), [`CypherParser.nested`](#cypherparsernested) và 20 chỗ khác.*

```java 26
boolean is(String expected) {
    return kind == Kind.WORD && text.equalsIgnoreCase(expected) || kind == Kind.SYMBOL && text.equals(expected);
}
```

- **Dòng 27.** `kind == Kind.WORD && text.equalsIgnoreCase(expected)`: Từ khóa viết hoa hay thường đều được. Chuỗi trong nháy và tên trong dấu `` ` `` không bao giờ được coi là từ khóa.

### `Token.name`

*Ai gọi: [`PatternParser.pattern`](#patternparserpattern), [`PatternParser.node`](#patternparsernode), [`PatternParser.edge`](#patternparseredge), [`TokenReader.name`](#tokenreadername), [`ValueParser.namedValue`](#valueparsernamedvalue), [`ValueParser.startsCall`](#valueparserstartscall) và 1 chỗ khác.*

```java 30
boolean name() {
    return kind == Kind.WORD || kind == Kind.QUOTED;
}
```

### `Token.wrong`

*Ai gọi: [`Functions.verify`](gia-tri.md#functionsverify), [`CypherParser.checkEnd`](#cypherparsercheckend), [`CypherParser.statement`](#cypherparserstatement), [`CypherParser.part`](#cypherparserpart), [`CypherParser.clause`](#cypherparserclause), [`CypherParser.create`](#cypherparsercreate) và 24 chỗ khác.*

```java 34
public DomainException wrong(String message, Object... args) {
    return bad("Câu Cypher sai ở dòng %d, ký tự %d: %s", line, column, message.formatted(args));
}
```

- **Dòng 34.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 35.** Mỗi từ tự biết mình ở đâu, nên lỗi nào cũng chỉ được đúng chỗ. Hàm trả về lỗi chứ không ném, nơi gọi viết `throw token.wrong(…)`. `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.

### `Token.toString`

*Ai gọi: thư viện, qua `Record.toString`.*

```java 38
@Override
public String toString() {
    return kind == Kind.END ? "hết câu" : "'" + text + "'";
}
```

- **Dòng 38.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Token.split`

*Ai gọi: [`TokenReader`](#tokenreader-tạo).*

```java 43
static List<Token> split(String text) {
    return new Reader(text).all();
}
```

### `Token.Reader`

Lớp lồng `private`: chỉ dùng trong lúc cắt, xong là bỏ.
Đi qua câu lệnh từng ký tự và cắt thành từng *token*, tức từng chữ có nghĩa.

```java 47
private static final class Reader {
    private final String text;
    private final List<Token> tokens = new ArrayList<>();
    private int at;
    private int line = 1;
    private int lineStart;

    Reader(String text) {
        this.text = text;
    }
```

- **Dòng 50.** `private int at;`: Đang ở ký tự thứ mấy.
- **Dòng 52.** `private int lineStart;`: Dòng hiện tại bắt đầu từ đâu, để tính ra số cột khi báo lỗi.

### `Token.Reader.all`

*Ai gọi: [`Token.split`](#tokensplit).*

```java 58
List<Token> all() {
    while (true) {
        skipBlank();
        int start = at;
        int column = start - lineStart + 1;
        int startLine = line;
        if (at == text.length()) {
            tokens.add(new Token(Kind.END, "", start, start, startLine, column));
            return tokens;
        }
        Token here = new Token(Kind.SYMBOL, text.substring(at, at + 1), start, start, startLine, column);
        char first = text.charAt(at);
        Kind kind;
        String value;
        if (first == '\'' || first == '"') {
            kind = Kind.STRING;
            value = string(here, first);
        } else if (first == '`') {
            kind = Kind.QUOTED;
            value = quoted(here);
        } else if (digit(at) || first == '.' && digit(at + 1)) {
            kind = number();
            value = text.substring(start, at);
        } else if (Character.isUnicodeIdentifierStart(text.codePointAt(at)) || first == '_') {
            kind = Kind.WORD;
            while (at < text.length() && Character.isUnicodeIdentifierPart(text.codePointAt(at))) {
                at += Character.charCount(text.codePointAt(at));
            }
            value = text.substring(start, at);
        } else {
            kind = Kind.SYMBOL;
            value = PAIRS.stream()
                    .filter(pair -> text.startsWith(pair, start))
                    .findFirst()
                    .orElse(here.text());
            if (value.length() == 1 && SINGLES.indexOf(first) < 0) {
                throw here.wrong("không hiểu ký tự '%s'", first);
            }
            at += value.length();
        }
        tokens.add(new Token(kind, value, start, at, startLine, column));
    }
}
```

- **Dòng 61.** `int start = at;`: Quay lại chỗ cũ.
- **Dòng 65.** Luôn có một từ "hết câu" ở cuối, để bộ đọc không phải kiểm tra quá giới hạn ở mọi chỗ.
- **Dòng 81.** `Character.isUnicodeIdentifierStart(text.codePointAt(at))`: Nhận chữ của mọi ngôn ngữ, nên biến tên `người` dùng được mà không cần dấu nháy.
- **Dòng 92.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

### `Token.Reader.skipBlank`

*Ai gọi: [`Token.Reader.all`](#tokenreaderall).*

```java 102
private void skipBlank() {
    while (at < text.length()) {
        if (text.startsWith("//", at)) {
            while (at < text.length() && text.charAt(at) != '\n') {
                at++;
            }
        } else if (text.startsWith("/*", at)) {
            int end = text.indexOf("*/", at + 2);
            int stop = end < 0 ? text.length() : end + 2;
            while (at < stop) {
                next();
            }
        } else if (Character.isWhitespace(text.charAt(at)) || text.charAt(at) == '\u00a0') {
            next();
        } else {
            return;
        }
    }
}
```

- **Dòng 106.** `at++;`: Bỏ qua chữ `EXISTS` hoặc `COUNT`, nơi gọi đã nhận ra nó.
- **Dòng 114.** `text.charAt(at) == '\u00a0'`: Khoảng trắng không ngắt, hay lẫn vào khi chép câu từ trang web. Mắt không thấy khác, máy thì có.

### `Token.Reader.next`

*Ai gọi: [`Token.Reader.skipBlank`](#tokenreaderskipblank), [`Token.Reader.string`](#tokenreaderstring), [`Token.Reader.quoted`](#tokenreaderquoted).*

```java 122
private void next() {
    if (text.charAt(at++) == '\n') {
        line++;
        lineStart = at;
    }
}
```

- **Dòng 125.** `lineStart = at;`: Nhớ chỗ bắt đầu dòng để tính số cột.

### `Token.Reader.string`

*Ai gọi: [`Token.Reader.all`](#tokenreaderall).*

```java 129
private String string(Token here, char quote) {
    StringBuilder value = new StringBuilder();
    at++;
    while (true) {
        if (at == text.length()) {
            throw here.wrong("chuỗi mở ở đây chưa được đóng");
        }
        char c = text.charAt(at);
        if (c == '\\' && at + 1 < text.length()) {
            at++;
            value.append(escaped(here));
        } else if (c == quote) {
            at++;
            return value.toString();
        } else {
            value.append(c);
            next();
        }
    }
}
```

- **Dòng 133.** `if (at == text.length()) {`: Báo ở chỗ **mở** dấu nháy, vì đó là chỗ người viết cần nhìn.
- **Dòng 137.** `if (c == '\\' && at + 1 < text.length()) {`: Dấu `\` báo ký tự đặc biệt, như `\n` là xuống dòng hay `\'` là dấu nháy.
- **Dòng 145.** `next();`: Khác `at++` ở chỗ có đếm dòng: chuỗi được phép xuống dòng.

### `Token.Reader.escaped`

*Ai gọi: [`Token.Reader.string`](#tokenreaderstring).*

```java 150
private char escaped(Token here) {
    char c = text.charAt(at++);
    return switch (c) {
        case 'n' -> '\n';
        case 't' -> '\t';
        case 'r' -> '\r';
        case 'b' -> '\b';
        case 'f' -> '\f';
        case '\\', '\'', '"', '`' -> c;
        case 'u' -> {
            if (!text.substring(at, Math.min(at + 4, text.length())).matches("[0-9a-fA-F]{4}")) {
                throw here.wrong("sau \\u phải là bốn chữ số thập lục phân");
            }
            at += 4;
            yield (char) Integer.parseInt(text.substring(at - 4, at), 16);
        }
        default -> throw here.wrong("không hiểu '\\%s' trong chuỗi, muốn viết dấu \\ thì viết hai lần", c);
    };
}
```

- **Dòng 160.** `matches` của `String`: cả chuỗi có đúng mẫu không. `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 164.** `\u1ea1` thành chữ `ạ`. Số viết theo hệ 16. `yield`: giá trị mà nhánh `switch` này cho ra.

### `Token.Reader.quoted`

Tên có dấu cách được đặt giữa hai dấu `` ` ``, như `` `họ và tên` ``.

*Ai gọi: [`Token.Reader.all`](#tokenreaderall).*

```java 170
private String quoted(Token here) {
    StringBuilder value = new StringBuilder();
    at++;
    while (at < text.length()) {
        char c = text.charAt(at);
        next();
        if (c != '`') {
            value.append(c);
        } else if (at < text.length() && text.charAt(at) == '`') {
            value.append('`');
            at++;
        } else {
            return value.toString();
        }
    }
    throw here.wrong("tên mở bằng dấu ` ở đây chưa được đóng");
}
```

- **Dòng 178.** `text.charAt(at) == '''`: Hai dấu liền nhau nghĩa là một dấu `` ` `` thật nằm trong tên.

### `Token.Reader.number`

*Ai gọi: [`Token.Reader.all`](#tokenreaderall).*

```java 188
private Kind number() {
    if (text.startsWith("0x", at) || text.startsWith("0X", at)) {
        at += 2;
        while (at < text.length() && Character.digit(text.charAt(at), 16) >= 0) {
            at++;
        }
        return Kind.INTEGER;
    }
    Kind kind = Kind.INTEGER;
    while (digit(at)) {
        at++;
    }
    // 1..3 là khoảng từ 1 tới 3, không phải số thực.
    if (at < text.length() && text.charAt(at) == '.' && digit(at + 1)) {
        kind = Kind.REAL;
        at++;
        while (digit(at)) {
            at++;
        }
    }
    if (at < text.length() && Character.toLowerCase(text.charAt(at)) == 'e') {
        int sign = at + 1 < text.length() && "+-".indexOf(text.charAt(at + 1)) >= 0 ? 1 : 0;
        if (digit(at + 1 + sign)) {
            kind = Kind.REAL;
            at += 1 + sign;
            while (digit(at)) {
                at++;
            }
        }
    }
    return kind;
}
```

- **Dòng 201.** Dấu chấm phải có chữ số đi sau mới là số thực. Nhờ vậy `1..3` vẫn là một khoảng.

### `Token.Reader.digit`

*Ai gọi: [`Token.Reader.all`](#tokenreaderall), [`Token.Reader.number`](#tokenreadernumber).*

```java 221
private boolean digit(int index) {
    return index < text.length() && text.charAt(index) >= '0' && text.charAt(index) <= '9';
}
```

### `Token.PAIRS`

```java 22
private static final List<String> PAIRS = List.of("<=", ">=", "<>", "..", "=~", "+=");
```

- **Dòng 22.** `private static final List<String> PAIRS`: Dấu hai ký tự phải được thử trước. Nếu không thì `>=` bị cắt thành `>` và `=`.

### `Token.SINGLES`

```java 23
private static final String SINGLES = "()[]{}<>=+-*/%^,.:;|$!&";
```

## `TokenReader.java`

*Lớp, 137 dòng, `query/cypher/syntax/TokenReader.java`.*

Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Token.Kind`](#tokenjava).

### Khai báo

```java 9
final class TokenReader {
    private static final Set<String> RESERVED = Set.of(
            "match",
            "optional",
            "where",
            "with",
            "return",
            "unwind",
            "union",
            "order",
            "skip",
            "limit",
            "create",
            "merge",
            "set",
            "remove",
            "delete",
            "detach",
            "and",
            "or",
            "xor",
            "not",
            "in",
            "is",
            "as",
            "case",
            "when",
            "then",
            "else",
            "end",
            "distinct",
            "on",
            "starts",
            "ends",
            "contains",
            "null",
            "true",
            "false");

    private final List<Token> tokens;
    private int at;
```

- **Dòng 10.** `private static final Set<String> RESERVED`: Những từ không dùng làm tên biến được. Cần thì viết trong dấu `` ` ``.
- **Dòng 48.** `tokens`: danh sách có thứ tự.

### `TokenReader (tạo)`

*Ai gọi: [`CypherParser`](#cypherparser-tạo).*

```java 51
TokenReader(String text) {
    this.tokens = Token.split(text);
}
```

### `TokenReader.peek`

*Ai gọi: [`CypherParser.checkEnd`](#cypherparsercheckend), [`CypherParser.part`](#cypherparserpart), [`CypherParser.clause`](#cypherparserclause), [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.create`](#cypherparsercreate), [`CypherParser.nested`](#cypherparsernested) và 28 chỗ khác.*

```java 57
Token peek() {
    return next(0);
}
```

### `TokenReader.next`

*Ai gọi: [`CypherParser.create`](#cypherparsercreate), [`PatternParser.pattern`](#patternparserpattern), [`TokenReader.peek`](#tokenreaderpeek), [`ValueParser.namedValue`](#valueparsernamedvalue), [`ValueParser.startsCall`](#valueparserstartscall), [`ValueParser.list`](#valueparserlist).*

```java 61
Token next(int ahead) {
    return tokens.get(Math.min(at + ahead, tokens.size() - 1));
}
```

- **Dòng 62.** `Math.min(at + ahead, tokens.size() - 1)`: Nhìn quá cuối thì luôn thấy "hết câu".

### `TokenReader.previous`

*Ai gọi: [`CypherParser.statement`](#cypherparserstatement), [`CypherParser.column`](#cypherparsercolumn), [`PatternParser.edge`](#patternparseredge).*

```java 65
Token previous() {
    return tokens.get(at - 1);
}
```

### `TokenReader.skip`

Bỏ qua từ đang đứng.

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting), [`ExpressionParser.signed`](#expressionparsersigned), [`ValueParser.literal`](#valueparserliteral), [`ValueParser.digits`](#valueparserdigits), [`ValueParser.subquery`](#valueparsersubquery).*

```java 70
void skip() {
    at++;
}
```

### `TokenReader.position`

Chỗ đang đọc, để đọc thử không được thì quay lại.

*Ai gọi: [`PatternParser.tryPattern`](#patternparsertrypattern).*

```java 75
int position() {
    return at;
}
```

### `TokenReader.backTo`

*Ai gọi: [`PatternParser.tryPattern`](#patternparsertrypattern).*

```java 79
void backTo(int position) {
    at = position;
}
```

### `TokenReader.accept`

Đúng từ này thì bước qua nó.

Hàm được gọi nhiều nhất: đúng từ mong đợi thì nuốt và trả về true, không thì đứng yên.

*Ai gọi: [`CypherParser.mode`](#cypherparsermode), [`CypherParser.checkEnd`](#cypherparsercheckend), [`CypherParser.statement`](#cypherparserstatement), [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.writingClause`](#cypherparserwritingclause), [`CypherParser.imports`](#cypherparserimports) và 37 chỗ khác.*

```java 84
boolean accept(String expected) {
    if (!peek().is(expected)) {
        return false;
    }
    at++;
    return true;
}
```

- **Dòng 85.** [`Token.is`](#tokenis): Có phải từ khóa hoặc dấu này không.

### `TokenReader.expect`

Phải là từ này, không thì câu sai.

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.writingClause`](#cypherparserwritingclause), [`CypherParser.nested`](#cypherparsernested), [`CypherParser.imports`](#cypherparserimports), [`CypherParser.listing`](#cypherparserlisting), [`CypherParser.forEach`](#cypherparserforeach) và 20 chỗ khác.*

```java 93
void expect(String expected) {
    if (!accept(expected)) {
        throw peek().wrong("cần '%s' nhưng lại gặp %s", expected, peek());
    }
}
```

- **Dòng 94.** [`TokenReader.accept`](#tokenreaderaccept): Đúng từ này thì bước qua nó.

### `TokenReader.name`

- `what`: đang chờ cái gì, để viết vào câu báo lỗi

*Ai gọi: [`ExpressionParser.postfix`](#expressionparserpostfix), [`ExpressionParser.projection`](#expressionparserprojection), [`ExpressionParser.target`](#expressionparsertarget), [`ExpressionParser.entries`](#expressionparserentries), [`PatternParser.labels`](#patternparserlabels), [`TokenReader.dotted`](#tokenreaderdotted) và 2 chỗ khác.*

```java 100
String name(String what) {
    if (!peek().name()) {
        throw peek().wrong("cần %s nhưng lại gặp %s", what, peek());
    }
    return tokens.get(at++).text();
}
```

### `TokenReader.dotted`

Tên có thể có dấu chấm, ví dụ `db.labels`.

*Ai gọi: [`CypherParser.listing`](#cypherparserlisting), [`ValueParser.call`](#valueparsercall).*

```java 108
String dotted(String what) {
    StringBuilder full = new StringBuilder(name(what));
    while (accept(".")) {
        full.append('.').append(name(what));
    }
    return full.toString();
}
```

### `TokenReader.variable`

*Ai gọi: [`CypherParser.readingClause`](#cypherparserreadingclause), [`CypherParser.imports`](#cypherparserimports), [`CypherParser.listing`](#cypherparserlisting), [`CypherParser.forEach`](#cypherparserforeach), [`CypherParser.column`](#cypherparsercolumn), [`PatternParser.pattern`](#patternparserpattern) và 6 chỗ khác.*

```java 116
String variable() {
    Token token = peek();
    if (token.kind() == Kind.WORD && RESERVED.contains(token.text().toLowerCase(Locale.ROOT))) {
        throw token.wrong("%s là từ khóa nên không dùng làm tên biến được ở đây", token);
    }
    return name("một giá trị hoặc tên biến");
}
```

### `TokenReader.integer`

*Ai gọi: [`PatternParser.steps`](#patternparsersteps), [`ValueParser.literal`](#valueparserliteral).*

```java 124
long integer() {
    Token token = tokens.get(at++);
    String digits = token.text();
    if (!digits.startsWith("0x") && !digits.startsWith("0X")) {
        // Long.decode coi số bắt đầu bằng 0 là số hệ tám, còn Cypher thì không.
        digits = digits.replaceFirst("^0+(?=\\d)", "");
    }
    try {
        return Long.decode(digits);
    } catch (NumberFormatException e) {
        throw token.wrong("số %s quá lớn", token.text());
    }
}
```

- **Dòng 129.** `replaceFirst("^0+(?=\\d)", "")`: `Long.decode` hiểu số bắt đầu bằng 0 là hệ 8, tức `010` thành 8. Bỏ số 0 ở đầu.

## `ValueParser.java`

*Lớp, 271 dòng, `query/cypher/syntax/ValueParser.java`.*

Đọc một giá trị đứng riêng: hằng số, biến, tham số, danh sách, CASE, lời gọi hàm, câu hỏi con.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Expr.Ask`](#exprjava), [`Expr.Literal`](#exprjava), [`Expr.Unary`](#exprjava), [`Expr.UnaryOf`](#exprjava), [`Expr.Variable`](#exprjava), [`Pattern.Choice`](#patternjava), [`Token.Kind`](#tokenjava), [`CypherValues`](gia-tri.md#cyphervaluesjava).

### Khai báo

```java 17
final class ValueParser {
    private final TokenReader tokens;
    private final ExpressionParser expressions;
    private final PatternParser patterns;
    private final Map<String, Object> parameters;
    private final CypherParser.FunctionCheck functions;

    ValueParser(
            TokenReader tokens,
            ExpressionParser expressions,
            PatternParser patterns,
            Map<String, Object> parameters,
            CypherParser.FunctionCheck functions) {
        this.tokens = tokens;
        this.expressions = expressions;
        this.patterns = patterns;
        this.parameters = parameters;
        this.functions = functions;
    }
```

- **Dòng 18.** `tokens`: [`TokenReader`](#tokenreaderjava). Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc.
- **Dòng 19.** `expressions`: [`ExpressionParser`](#expressionparserjava). Đọc biểu thức.
- **Dòng 20.** `patterns`: [`PatternParser`](#patternparserjava). Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`.
- **Dòng 21.** `parameters`: bảng tra từ khóa ra giá trị.
- **Dòng 22.** `functions`: [`CypherParser.FunctionCheck`](#cypherparserjava). Biết có những hàm nào và mỗi hàm cần mấy giá trị.

### `ValueParser.value`

*Ai gọi: [`ExpressionParser.postfix`](#expressionparserpostfix), [`ExpressionParser.target`](#expressionparsertarget).*

```java 37
Expr value() {
    Token token = tokens.peek();
    if (token.is("(")) {
        return parenthesis();
    }
    if (token.is("[")) {
        return list();
    }
    if (token.is("{")) {
        return new Expr.MapOf(expressions.entries());
    }
    if (tokens.accept("$")) {
        return parameter(token);
    }
    if (tokens.accept("CASE")) {
        return cases();
    }
    Expr literal = literal(token);
    return literal == null ? namedValue(token) : literal;
}
```

- **Dòng 39.** [`Token.is`](#tokenis): Có phải từ khóa hoặc dấu này không.
- **Dòng 46.** [`ExpressionParser.entries`](#expressionparserentries): Các cặp tên và giá trị trong ngoặc nhọn.
- **Dòng 48.** [`TokenReader.accept`](#tokenreaderaccept): Đúng từ này thì bước qua nó.
- **Dòng 55.** [`ValueParser.namedValue`](#valueparsernamedvalue): Thứ bắt đầu bằng một cái tên: câu hỏi con, lời gọi hàm, hoặc một biến.

### `ValueParser.literal`

- Trả về: null nếu đây không phải hằng số

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 59
private Expr literal(Token token) {
    if (token.kind() == Kind.END) {
        throw token.wrong("câu chưa viết xong, còn thiếu một giá trị");
    }
    if (token.kind() == Kind.INTEGER) {
        return new Literal(tokens.integer());
    }
    if (token.kind() == Kind.REAL) {
        tokens.skip();
        return new Literal(Double.valueOf(token.text()));
    }
    if (token.kind() == Kind.STRING) {
        tokens.skip();
        return new Literal(token.text());
    }
    if (tokens.accept("NULL")) {
        return new Literal(null);
    }
    if (tokens.accept("TRUE")) {
        return new Literal(true);
    }
    return tokens.accept("FALSE") ? new Literal(false) : null;
}
```

- **Dòng 67.** [`TokenReader.skip`](#tokenreaderskip): Bỏ qua từ đang đứng.

### `ValueParser.namedValue`

Thứ bắt đầu bằng một cái tên: câu hỏi con, lời gọi hàm, hoặc một biến.

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 84
private Expr namedValue(Token token) {
    Token after = tokens.next(1);
    if (after.is("(") && (token.is("shortestPath") || token.is("allShortestPaths"))) {
        return paths();
    }
    if (after.is("{") && token.is("EXISTS")) {
        return subquery(Ask.EXISTS);
    }
    if (after.is("{") && token.is("COUNT")) {
        return subquery(Ask.COUNT);
    }
    if (token.name() && (after.is("(") || after.is(".") && startsCall())) {
        return call();
    }
    return new Variable(tokens.variable());
}
```

- **Dòng 87.** [`ValueParser.paths`](#valueparserpaths): Đường đi ngắn nhất viết như một giá trị: một đường (hoặc null), hay danh sách mọi đường.
- **Dòng 95.** [`ValueParser.startsCall`](#valueparserstartscall): Tên hàm có thể có dấu chấm, ví dụ `date.truncate(…)`; còn `n.tên` thì không có ngoặc đi sau.

### `ValueParser.parameter`

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 101
private Expr parameter(Token start) {
    String name = tokens.peek().kind() == Kind.INTEGER ? digits() : tokens.name("tên tham số");
    if (!parameters.containsKey(name)) {
        throw start.wrong("chưa có giá trị cho tham số $%s", name);
    }
    return new Literal(CypherValues.of(parameters.get(name)));
}
```

- **Dòng 102.** [`ValueParser.digits`](#valueparserdigits): Tham số được đặt tên bằng số, ví dụ `$1`.
- **Dòng 106.** `return new Literal(CypherValues.of(parameters.get(name)));`: Giá trị tham số đi thẳng vào cây như một giá trị, không bao giờ được đọc như mã. Đây là lý do dùng tham số thì không bị chèn câu lệnh (*injection*).

### `ValueParser.digits`

Tham số được đặt tên bằng số, ví dụ `$1`.

*Ai gọi: [`ValueParser.parameter`](#valueparserparameter).*

```java 110
private String digits() {
    Token token = tokens.peek();
    tokens.skip();
    return token.text();
}
```

### `ValueParser.paths`

Đường đi ngắn nhất viết như một giá trị: một đường (hoặc null), hay danh sách mọi đường.

*Ai gọi: [`ValueParser.namedValue`](#valueparsernamedvalue).*

```java 117
private Expr paths() {
    Pattern pattern = patterns.pattern();
    String name = patterns.hiddenName();
    Pattern named = new Pattern(name, pattern.nodes(), pattern.edges(), pattern.choice());
    Expr all = new Expr.Subquery(Ask.PATHS, List.of(named), null, new Variable(name));
    return pattern.choice() == Choice.ALL_SHORTEST ? all : new Expr.Call("head", false, List.of(all));
}
```

- **Dòng 119.** [`PatternParser.hiddenName`](#patternparserhiddenname): Tên cho đỉnh, cạnh, đường đi mà người viết không đặt tên.
- **Dòng 122.** `new Expr.Call("head", false, List.of(all))`: Một đường ngắn nhất chính là phần tử đầu của danh sách.

### `ValueParser.startsCall`

Tên hàm có thể có dấu chấm, ví dụ `date.truncate(…)`; còn `n.tên` thì không có ngoặc đi sau.

*Ai gọi: [`ValueParser.namedValue`](#valueparsernamedvalue).*

```java 126
private boolean startsCall() {
    int ahead = 1;
    while (tokens.next(ahead).is(".") && tokens.next(ahead + 1).name()) {
        ahead += 2;
    }
    return tokens.next(ahead).is("(");
}
```

### `ValueParser.parenthesis`

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 134
private Expr parenthesis() {
    Pattern pattern = patterns.tryPattern();
    if (pattern != null) {
        return new Expr.Subquery(Ask.PREDICATE, List.of(pattern), null, null);
    }
    tokens.expect("(");
    Expr value = expressions.expression();
    tokens.expect(")");
    return value;
}
```

- **Dòng 135.** [`PatternParser.tryPattern`](#patternparsertrypattern): Đọc thử một mẫu có ít nhất một cạnh.
- **Dòng 139.** [`TokenReader.expect`](#tokenreaderexpect): Phải là từ này, không thì câu sai.

### `ValueParser.list`

Dấu `[` mở đầu ba thứ khác nhau, và phải đọc thêm mới biết là thứ nào:

| Viết | Là gì |
|---|---|
| `[1, 2, 3]` | Danh sách |
| `[x IN ds WHERE … \| …]` | Lọc và đổi từng phần tử |
| `[(a)-->(b) \| b.tên]` | Tìm theo mẫu, gom thành danh sách |

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 145
private Expr list() {
    tokens.expect("[");
    if (tokens.accept("]")) {
        return new Expr.ListOf(List.of());
    }
    if (tokens.peek().name() && tokens.next(1).is("IN")) {
        return comprehension();
    }
    boolean maybePattern =
            tokens.peek().is("(") || tokens.peek().name() && tokens.next(1).is("=");
    Pattern pattern = maybePattern ? patterns.tryPattern() : null;
    if (pattern != null) {
        return patternList(pattern);
    }
    List<Expr> items = expressions.expressions();
    tokens.expect("]");
    return new Expr.ListOf(items);
}
```

- **Dòng 147.** `if (tokens.accept("]")) {`: Danh sách rỗng.
- **Dòng 150.** `if (tokens.peek().name() && tokens.next(1).is("IN")) {`: Nhìn trước hai chữ: một cái tên rồi tới `IN`.
- **Dòng 151.** [`ValueParser.comprehension`](#valueparsercomprehension): `[x IN list WHERE … | value]`, đã đọc dấu mở ngoặc.
- **Dòng 155.** `tryPattern()`: Thử đọc như một mẫu. Không được thì lùi lại, vì `(` cũng có thể mở một phép tính như `[(1 + 2)]`.
- **Dòng 157.** [`ValueParser.patternList`](#valueparserpatternlist): `[(a)-->(b) WHERE … | value]`, đã đọc xong mẫu.

### `ValueParser.comprehension`

`[x IN list WHERE … | value]`, đã đọc dấu mở ngoặc.

*Ai gọi: [`ValueParser.list`](#valueparserlist).*

```java 165
private Expr comprehension() {
    String variable = tokens.variable();
    tokens.expect("IN");
    Expr list = expressions.expression();
    Expr where = expressions.where();
    Expr result = tokens.accept("|") ? expressions.expression() : null;
    tokens.expect("]");
    return new Expr.Comprehension(variable, list, where, result);
}
```

### `ValueParser.patternList`

`[(a)-->(b) WHERE … | value]`, đã đọc xong mẫu.

*Ai gọi: [`ValueParser.list`](#valueparserlist).*

```java 176
private Expr patternList(Pattern pattern) {
    if (!tokens.peek().is("WHERE") && !tokens.peek().is("|")) {
        throw tokens.peek().wrong("sau mẫu phải là dấu | và giá trị cần lấy, ví dụ [(a)-->(b) | b.tên]");
    }
    Expr where = expressions.where();
    tokens.expect("|");
    Expr result = expressions.expression();
    tokens.expect("]");
    return new Expr.Subquery(Ask.LIST, List.of(pattern), where, result);
}
```

- **Dòng 178.** Câu báo lỗi có luôn ví dụ viết đúng.

### `ValueParser.cases`

Hai kiểu: `CASE WHEN tuổi > 18 THEN …` và `CASE tuổi WHEN 18 THEN …`.

*Ai gọi: [`ValueParser.value`](#valueparservalue).*

```java 187
private Expr cases() {
    Expr subject = tokens.peek().is("WHEN") ? null : expressions.expression();
    List<Expr.When> branches = new ArrayList<>();
    while (tokens.accept("WHEN")) {
        Expr condition = expressions.expression();
        tokens.expect("THEN");
        branches.add(new Expr.When(condition, expressions.expression()));
    }
    if (branches.isEmpty()) {
        throw tokens.peek().wrong("CASE phải có ít nhất một WHEN");
    }
    Expr otherwise = tokens.accept("ELSE") ? expressions.expression() : null;
    tokens.expect("END");
    return new Expr.Case(subject, branches, otherwise);
}
```

- **Dòng 188.** Có giá trị đứng ngay sau `CASE` là kiểu thứ hai.
- **Dòng 198.** Không có `ELSE` mà không nhánh nào đúng thì kết quả là `null`.

### `ValueParser.subquery`

`EXISTS { (n)-->(:tài_khoản) }` hoặc `COUNT { … }`.

*Ai gọi: [`ValueParser.namedValue`](#valueparsernamedvalue).*

```java 203
private Expr subquery(Ask ask) {
    tokens.skip();
    tokens.expect("{");
    tokens.accept("MATCH");
    List<Pattern> matched = patterns.patterns();
    Expr where = expressions.where();
    tokens.expect("}");
    return new Expr.Subquery(ask, matched, where, null);
}
```

- **Dòng 206.** `accept("MATCH");`: Viết hay không viết chữ `MATCH` đều được.

### `ValueParser.call`

*Ai gọi: [`ValueParser.namedValue`](#valueparsernamedvalue).*

```java 213
private Expr call() {
    Token start = tokens.peek();
    String function = tokens.dotted("tên hàm").toLowerCase(Locale.ROOT);
    tokens.expect("(");
    for (Expr.Quantifier quantifier : Expr.Quantifier.values()) {
        if (start.is(quantifier.name())) {
            return quantified(quantifier);
        }
    }
    if (function.equals("reduce")) {
        return reduce();
    }
    if (function.equals("exists")) {
        return exists();
    }
    if (function.equals("count") && tokens.accept("*")) {
        tokens.expect(")");
        return new Expr.Call("count", false, List.of());
    }
    boolean distinct = tokens.accept("DISTINCT");
    List<Expr> arguments = tokens.peek().is(")") ? List.of() : expressions.expressions();
    tokens.expect(")");
    functions.verify(start, function, distinct, arguments);
    return new Expr.Call(function, distinct, arguments);
}
```

- **Dòng 215.** [`TokenReader.dotted`](#tokenreaderdotted): Tên có thể có dấu chấm, ví dụ `db.labels`.
- **Dòng 235.** `functions.verify(start, function, distinct, arguments);`: Sai tên hàm thì báo ngay, kèm vị trí và gợi ý tên gần đúng.

### `ValueParser.exists`

*Ai gọi: [`ValueParser.call`](#valueparsercall).*

```java 239
private Expr exists() {
    Pattern pattern = patterns.tryPattern();
    Expr asked = pattern != null
            ? new Expr.Subquery(Ask.PREDICATE, List.of(pattern), null, null)
            : new UnaryOf(Unary.IS_NOT_NULL, expressions.expression());
    tokens.expect(")");
    return asked;
}
```

### `ValueParser.quantified`

`all(x IN ds WHERE x > 0)`, `any`, `none`, `single`.

*Ai gọi: [`ValueParser.call`](#valueparsercall).*

```java 248
private Expr quantified(Expr.Quantifier quantifier) {
    String variable = tokens.variable();
    tokens.expect("IN");
    Expr list = expressions.expression();
    tokens.expect("WHERE");
    Expr where = expressions.expression();
    tokens.expect(")");
    return new Expr.Quantified(quantifier, variable, list, where);
}
```

- **Dòng 252.** `expect("WHERE");`: Khác với danh sách: ở đây bắt buộc phải có điều kiện.

### `ValueParser.reduce`

`reduce(tổng = 0, x IN ds | tổng + x)`: đi qua danh sách và cộng dồn.

*Ai gọi: [`ValueParser.call`](#valueparsercall).*

```java 258
private Expr reduce() {
    String total = tokens.variable();
    tokens.expect("=");
    Expr start = expressions.expression();
    tokens.expect(",");
    String variable = tokens.variable();
    tokens.expect("IN");
    Expr list = expressions.expression();
    tokens.expect("|");
    Expr step = expressions.expression();
    tokens.expect(")");
    return new Expr.Reduce(total, start, variable, list, step);
}
```

- **Dòng 259.** `String total = tokens.variable();`: Tên biến mang kết quả dở dang.
- **Dòng 267.** `Expr step = expressions.expression();`: Cách tính kết quả mới từ kết quả cũ và phần tử hiện tại.

## `AggregateCalls.java`

*Lớp, 33 dòng, `query/cypher/check/AggregateCalls.java`.*

Nhận ra những chỗ gọi hàm gộp, tức là hàm lấy nhiều dòng để ra một giá trị, trong một biểu thức.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Expr`](#exprjava).

### Khai báo

```java 8
public final class AggregateCalls {
    private static final Set<String> FUNCTIONS = Set.of("count", "sum", "avg", "min", "max", "collect");

    private AggregateCalls() {}
```

- **Dòng 9.** `FUNCTIONS`: tập hợp không trùng.

### `AggregateCalls.isAggregate`

*Ai gọi: [`AggregateCalls.of`](#aggregatecallsof), [`SemanticChecker.verify`](#semanticcheckerverify-2), [`Functions.verify`](gia-tri.md#functionsverify).*

```java 13
public static boolean isAggregate(String function) {
    return FUNCTIONS.contains(function);
}
```

### `AggregateCalls.isIn`

*Ai gọi: [`Aggregation`](chay.md#aggregation-tạo), [`Projection.hasAggregate`](chay.md#projectionhasaggregate), [`ProjectionBuilder.keepsMeaning`](chay.md#projectionbuilderkeepsmeaning), [`ProjectionBuilder.addShapeStep`](chay.md#projectionbuilderaddshapestep).*

```java 17
public static boolean isIn(Expr expr) {
    return !of(expr).isEmpty();
}
```

- **Dòng 18.** [`AggregateCalls.of`](#aggregatecallsof): Mọi lần gọi hàm gộp trong một biểu thức.

### `AggregateCalls.of`

Mọi lần gọi hàm gộp trong một biểu thức.

*Ai gọi: [`AggregateCalls.isIn`](#aggregatecallsisin), [`Aggregation`](chay.md#aggregation-tạo), [`ProjectionBuilder.sortColumnsOf`](chay.md#projectionbuildersortcolumnsof).*

```java 22
public static Set<Expr> of(Expr expr) {
    if (expr instanceof Expr.Call call && isAggregate(call.function())) {
        return Set.of(call);
    }
    Set<Expr> found = new LinkedHashSet<>();
    expr.map(child -> {
        found.addAll(of(child));
        return child;
    });
    return found;
}
```

- **Dòng 27.** [`Expr.map`](#exprmap): Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

## `CypherSchemaCheck.java`

*Lớp, 324 dòng, `query/cypher/check/CypherSchemaCheck.java`.*

Tìm những chỗ đúng luật Cypher nhưng chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hoặc hỏi thuộc tính mà loại đó không có. Người viết thì Cypher để yên. Câu do AI viết thì phải sửa hoặc báo, nếu không người hỏi sẽ tưởng là không có dữ liệu.

Sửa hoặc báo những câu AI viết "đúng văn phạm mà không ra gì". Cùng mục đích với [`GremlinSchemaCheck`](gremlin.md#gremlinschemacheckjava), nhưng ở đây còn **tự sửa** được.

```text
AI viết:   MATCH (a:nguoi)-[:chuyen_tien]->(b:nguoi)
Schema:    chuyen_tien đi từ tai_khoan tới tai_khoan; người -[:mo]-> tài khoản
Sửa thành: MATCH (a:nguoi)-[:`mo`]->(:`tai_khoan`)-[:chuyen_tien]->(:`tai_khoan`)<-[:`mo`]-(b:nguoi)
```

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `NavigableMap` (bảng tra có thứ tự, hỏi được khóa gần nhất), `Set` (tập hợp không trùng), `TreeMap` (bảng tra luôn sắp theo khóa).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Search`](../graphdata/kieu.md#searchjava), [`Clause`](#clausejava), [`Expr`](#exprjava), [`Pattern`](#patternjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 32
public final class CypherSchemaCheck {
    private static final int SAMPLE = 100;

    private final LimitedGraphSession data;
    private final Schema schema;
    private final Map<String, List<? extends Label>> known = new HashMap<>();
    private final NavigableMap<Integer, Repair> repairs = new TreeMap<>();
```

- **Dòng 35.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 36.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 37.** `known`: bảng tra từ khóa ra giá trị.
- **Dòng 38.** Xếp theo vị trí trong câu, để lấy ra từ cuối lên đầu.

### `CypherSchemaCheck (tạo)`

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 40
private CypherSchemaCheck(LimitedGraphSession data) {
    this.data = data;
    this.schema = data.schema();
}
```

### `CypherSchemaCheck.Repair`

Cách sửa một cạnh trong câu.

- `turn`: xoay mũi tên lại
- `before`: cùng với `after` là đoạn đường còn thiếu ở bên trái và bên phải của cạnh

```java 51
private record Repair(Pattern.Edge edge, boolean turn, String before, String after) {
```

### `CypherSchemaCheck.Repair.apply`

Sửa thẳng trên chữ, theo vị trí mà [`Token`](#tokenjava) đã ghi. Nhờ vậy phần còn lại của câu giữ nguyên từng dấu cách.

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 52
void apply(StringBuilder text) {
    text.insert(edge.end(), after);
    if (turn && edge.direction() == Direction.OUT) {
        text.deleteCharAt(edge.end() - 1).insert(edge.start(), '<');
    } else if (turn) {
        text.insert(edge.end(), '>').deleteCharAt(edge.start());
    }
    text.insert(edge.start(), before);
}
```

### `CypherSchemaCheck.repair`

Sửa những cạnh mà schema cho biết chắc phải viết thế nào: xoay mũi tên viết ngược, và thêm đoạn đường bị bỏ qua. Chỗ nào không chắc thì báo lỗi, kèm cách viết đúng.

*Ai gọi: [`CypherEngine.verify`](#cypherengineverify).*

```java 67
public static String repair(LimitedGraphSession data, Clause.Statement statement, String query) {
    CypherSchemaCheck fit = new CypherSchemaCheck(data);
    // Một biến có thể được nói rõ loại ở một chỗ và dùng ở chỗ khác, nên đọc hết các loại trước.
    fit.walk(statement, new Visitor() {
        @Override
        public void pattern(Pattern pattern) {
            fit.learn(pattern);
        }
    });
    Set<String> renamed = new HashSet<>();
    statement.parts().forEach(part -> renamed(part, renamed));
    renamed.forEach(fit.known::remove);
    fit.walk(statement, new Visitor() {
        @Override
        public void pattern(Pattern pattern) {
            fit.check(pattern);
        }

        @Override
        public void property(String variable, String key) {
            fit.check(variable, key);
        }

        @Override
        public void searched(String variable, String key) {
            fit.checkText(variable, key);
        }
    });
    StringBuilder text = new StringBuilder(query);
    // Sửa từ cuối lên đầu để vị trí của những cạnh đứng trước không bị lệch.
    fit.repairs.descendingMap().values().forEach(repair -> repair.apply(text));
    return text.toString();
}
```

- **Dòng 77.** [`CypherSchemaCheck.renamed`](#cypherschemacheckrenamed): Những tên được WITH hoặc UNWIND gán cho thứ khác, nên không còn chắc là đỉnh hay cạnh nào.
- **Dòng 78.** `renamed.forEach(fit.known::remove);`: `WITH b AS a` làm `a` không còn là đỉnh cũ. Không chắc thì bỏ, không sửa bừa.

### `CypherSchemaCheck.Visitor`

```java 101
private interface Visitor {
    void pattern(Pattern pattern);
```

- **Dòng 102.** `pattern`. Ai gọi: [`CypherSchemaCheck.walk`](#cypherschemacheckwalk), [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2).

### `CypherSchemaCheck.Visitor.property`

*Ai gọi: [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2).*

```java 104
default void property(String variable, String key) {}
```

### `CypherSchemaCheck.Visitor.searched`

Thuộc tính được đưa cho hàm search().

*Ai gọi: [`CypherSchemaCheck.walk`](#cypherschemacheckwalk-2).*

```java 107
default void searched(String variable, String key) {}
```

### `CypherSchemaCheck.walk`

Đi qua mọi ngóc ngách của câu lệnh và gọi `visitor` cho từng mẫu, từng biểu thức. Mẫu **Visitor**: phần "đi" viết một lần, phần "làm gì" do người gọi đưa vào.

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 110
private void walk(Clause.Statement statement, Visitor visitor) {
    for (List<Clause> part : statement.parts()) {
        for (Clause clause : part) {
            switch (clause) {
                case Clause.Match match -> {
                    match.patterns().forEach(visitor::pattern);
                    walk(match.where(), visitor);
                }
                case Clause.Project project -> {
                    project.columns().forEach(column -> walk(column.value(), visitor));
                    project.order().forEach(order -> walk(order.value(), visitor));
                    walk(project.where(), visitor);
                }
                case Clause.Nested nested -> walk(nested.statement(), visitor);
                default -> {}
            }
        }
    }
}
```

- **Dòng 113.** `switch (clause) {`: Mỗi loại lệnh cất biểu thức ở chỗ khác nhau.
- **Dòng 123.** Câu con thì đi tiếp vào trong.

### `CypherSchemaCheck.walk (2)`

*Ai gọi: [`CypherSchemaCheck.walk`](#cypherschemacheckwalk).*

```java 130
private void walk(Expr expr, Visitor visitor) {
    if (expr == null) {
        return;
    }
    if (expr instanceof Expr.PropertyOf(Expr.Variable(String name), String key)) {
        visitor.property(name, key);
    }
    if (expr instanceof Expr.Call call
            && call.function().equalsIgnoreCase("search")
            && !call.arguments().isEmpty()
            && call.arguments().getFirst() instanceof Expr.PropertyOf(Expr.Variable(String name), String key)) {
        visitor.searched(name, key);
    }
    if (expr instanceof Expr.Subquery subquery) {
        subquery.patterns().forEach(visitor::pattern);
        walk(subquery.where(), visitor);
        walk(subquery.result(), visitor);
        return;
    }
    expr.map(child -> {
        walk(child, visitor);
        return child;
    });
}
```

- **Dòng 141.** [`CypherSchemaCheck.Visitor.searched`](#cypherschemacheckvisitorsearched): Thuộc tính được đưa cho hàm search().
- **Dòng 149.** [`Expr.map`](#exprmap): Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

### `CypherSchemaCheck.renamed`

Những tên được WITH hoặc UNWIND gán cho thứ khác, nên không còn chắc là đỉnh hay cạnh nào.

Tìm những tên được đặt lại giữa câu, như `WITH a.tên AS x`. Sau đó `x` không còn là đỉnh nữa, nên không sửa theo schema được.

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 156
private static void renamed(List<Clause> clauses, Set<String> names) {
    for (Clause clause : clauses) {
        switch (clause) {
            case Clause.Project project ->
                project.columns().stream()
                        .filter(column -> !(column.value() instanceof Expr.Variable(String name)
                                && name.equals(column.name())))
                        .forEach(column -> names.add(column.name()));
            case Clause.Unwind unwind -> names.add(unwind.variable());
            case Clause.Nested nested -> nested.statement().parts().forEach(part -> renamed(part, names));
            default -> {}
        }
    }
}
```

- **Dòng 161.** `WITH a` hay `WITH a AS a` thì không đổi tên gì.
- **Dòng 163.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `CypherSchemaCheck.learn`

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 171
private void learn(Pattern pattern) {
    pattern.nodes().stream()
            .filter(node -> !node.labels().isEmpty())
            .forEach(node -> known.putIfAbsent(
                    node.variable(),
                    node.labels().stream().map(schema::vertexLabel).toList()));
    pattern.edges().stream()
            .filter(edge -> !edge.labels().isEmpty() && !edge.many())
            .forEach(edge -> known.putIfAbsent(edge.variable(), family(edge)));
}
```

- **Dòng 172.** `pattern.nodes().stream()`: Biến đổi `(a:nguoi {ten:'An'})` thành ba điều kiện riêng: loại, tên, và "đã có giá trị". Từ đây mọi thứ đều là điều kiện, xử lý chung một cách.
- **Dòng 174.** `putIfAbsent` của `Map`: chỉ đặt khi chưa có, trả về giá trị đang có.

### `CypherSchemaCheck.family`

*Ai gọi: [`CypherSchemaCheck.learn`](#cypherschemachecklearn), [`CypherSchemaCheck.check`](#cypherschemacheckcheck).*

```java 182
private List<EdgeLabel> family(Pattern.Edge edge) {
    return edge.labels().stream()
            .map(schema::edgeLabel)
            .flatMap(label -> schema.family(label).stream())
            .distinct()
            .toList();
}
```

- **Dòng 185.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.
- **Dòng 186.** `distinct` của `Stream`: bỏ phần tử trùng.

### `CypherSchemaCheck.check`

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 190
private void check(Pattern pattern) {
    for (int i = 0; i < pattern.edges().size(); i++) {
        Pattern.Edge edge = pattern.edges().get(i);
        if (edge.labels().isEmpty() || edge.many() || edge.direction() == Direction.BOTH) {
            continue;
        }
        Pattern.Node left = pattern.nodes().get(i);
        Pattern.Node right = pattern.nodes().get(i + 1);
        boolean forward = edge.direction() == Direction.OUT;
        Pattern.Node from = forward ? left : right;
        Pattern.Node to = forward ? right : left;
        List<EdgeLabel> labels = family(edge);
        if (labels.isEmpty() || links(labels, from, to)) {
            continue;
        }
        if (links(labels, to, from)) {
            repairs.put(edge.start(), new Repair(edge, true, "", ""));
            continue;
        }
        EdgeLabel label = labels.getFirst();
        String type = label.sourceLabel();
        boolean single =
                labels.size() == 1 && type.equals(label.targetLabel()) && pattern.choice() == Pattern.Choice.EVERY;
        String before = single ? owner(left, label) : null;
        String after = single ? owner(right, label) : null;
        // Hỏi "An chuyển tiền cho ai" thì dễ viết thẳng người tới người, trong khi tiền đi từ tài khoản tới tài
        // khoản.
        if (before != null && after != null) {
            repairs.put(
                    edge.start(),
                    new Repair(
                            edge,
                            false,
                            before.isEmpty() ? "" : before + "(:`%s`)".formatted(type),
                            after.isEmpty() ? "" : "(:`%s`)".formatted(type) + reversed(after)));
            continue;
        }
        throw bad(
                "Cạnh '%s' đi từ '%s' tới '%s', nên phải viết (:`%s`)-[:`%s`]->(:`%s`)",
                label.name(),
                label.sourceLabel(),
                label.targetLabel(),
                label.sourceLabel(),
                label.name(),
                label.targetLabel());
    }
}
```

- **Dòng 194.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 205.** `if (links(labels, to, from)) {`: Viết xuôi không được mà viết ngược được thì chắc chắn là ngược mũi tên.
- **Dòng 213.** [`CypherSchemaCheck.owner`](#cypherschemacheckowner): Bước đi từ đỉnh này tới loại mà cạnh thật sự nối, ví dụ từ người tới tài khoản của người đó.
- **Dòng 217.** `if (before != null && after != null) {`: Bỏ sót một đoạn đường: thêm đoạn từ người tới tài khoản ở hai đầu.

### `CypherSchemaCheck.owner`

Bước đi từ đỉnh này tới loại mà cạnh thật sự nối, ví dụ từ người tới tài khoản của người đó. Không cần đi thêm thì là chuỗi rỗng. Không chắc phải đi thế nào thì là null.

*Ai gọi: [`CypherSchemaCheck.check`](#cypherschemacheckcheck).*

```java 242
private String owner(Pattern.Node node, EdgeLabel wanted) {
    String thing = wanted.sourceLabel();
    if (could(node, thing)) {
        return "";
    }
    List<? extends Label> labels = known.get(node.variable());
    if (labels.size() != 1) {
        return null;
    }
    String owner = labels.getFirst().name();
    List<EdgeLabel> between = schema.edgeLabels().stream()
            .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT
                    && (label.sourceLabel().equals(owner)
                                    && label.targetLabel().equals(thing)
                            || label.sourceLabel().equals(thing)
                                    && label.targetLabel().equals(owner)))
            .toList();
    if (between.size() != 1) {
        return null;
    }
    EdgeLabel label = between.getFirst();
    boolean out = label.sourceLabel().equals(owner);
    if (!belongs(thing, label, out ? Direction.IN : Direction.OUT)) {
        return null;
    }
    return (out ? "-[:`%s`]->" : "<-[:`%s`]-").formatted(label.name());
}
```

- **Dòng 244.** [`CypherSchemaCheck.could`](#cypherschemacheckcould): Đỉnh này có thể thuộc loại đó không.
- **Dòng 252.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 259.** `if (between.size() != 1) {`: Có hai loại quan hệ giữa người và tài khoản thì không biết chọn loại nào. Không đoán.
- **Dòng 264.** [`CypherSchemaCheck.belongs`](#cypherschemacheckbelongs): Mỗi tài khoản chỉ có một chủ thì "chuyển cho An" chắc chắn là chuyển vào tài khoản của An.

### `CypherSchemaCheck.belongs`

Mỗi tài khoản chỉ có một chủ thì "chuyển cho An" chắc chắn là chuyển vào tài khoản của An. Còn một người làm ra nhiều phần mềm thì "quen phần mềm" không có nghĩa là quen người làm ra nó.

*Ai gọi: [`CypherSchemaCheck.owner`](#cypherschemacheckowner).*

```java 274
private boolean belongs(String thing, EdgeLabel label, Direction toOwner) {
    List<Long> owners = data.vertices(Search.label(thing))
            .limit(SAMPLE)
            .map(vertex -> data.edges(vertex.id(), toOwner, List.of(label.name()))
                    .limit(2)
                    .count())
            .toList();
    return owners.contains(1L) && !owners.contains(2L);
}
```

- **Dòng 276.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 279.** `count` của `Stream`: đếm.
- **Dòng 281.** `return owners.contains(1L) && !owners.contains(2L);`: Nhìn 100 mẫu thật: mỗi tài khoản có đúng một chủ thì mới được coi "chuyển cho An" là "vào tài khoản của An".

### `CypherSchemaCheck.reversed`

*Ai gọi: [`CypherSchemaCheck.check`](#cypherschemacheckcheck).*

```java 284
private static String reversed(String step) {
    return step.startsWith("<") ? step.substring(1) + ">" : "<" + step.substring(0, step.length() - 1);
}
```

### `CypherSchemaCheck.links`

*Ai gọi: [`CypherSchemaCheck.check`](#cypherschemacheckcheck).*

```java 288
private boolean links(List<EdgeLabel> labels, Pattern.Node from, Pattern.Node to) {
    return labels.stream().anyMatch(label -> could(from, label.sourceLabel()) && could(to, label.targetLabel()));
}
```

### `CypherSchemaCheck.could`

Đỉnh này có thể thuộc loại đó không. Chưa biết loại thì là có thể.

*Ai gọi: [`CypherSchemaCheck.owner`](#cypherschemacheckowner), [`CypherSchemaCheck.links`](#cypherschemachecklinks).*

```java 293
private boolean could(Pattern.Node node, String label) {
    List<? extends Label> labels = known.get(node.variable());
    return labels == null || labels.stream().anyMatch(one -> one.name().equals(label));
}
```

### `CypherSchemaCheck.checkText`

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 298
private void checkText(String variable, String key) {
    List<Property> found = known.getOrDefault(variable, List.of()).stream()
            .flatMap(label -> label.property(key).stream())
            .toList();
    if (found.isEmpty() || found.stream().anyMatch(property -> property.dataType() == DataType.TEXT)) {
        return;
    }
    throw bad("'%s' không phải là chữ nên không dùng search() được. Hãy so sánh bằng =, <, >, <=, >=", key);
}
```

- **Dòng 300.** `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.

### `CypherSchemaCheck.check (2)`

*Ai gọi: [`CypherSchemaCheck.repair`](#cypherschemacheckrepair).*

```java 308
private void check(String variable, String key) {
    List<? extends Label> labels = known.get(variable);
    if (labels == null || labels.isEmpty() || SemanticChecker.isId(schema, key) || AlgorithmResults.isResult(key)) {
        return;
    }
    if (labels.stream().anyMatch(label -> label.property(key).isPresent())) {
        return;
    }
    String owners = Stream.<Label>concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
            .filter(label -> label.property(key).isPresent())
            .map(label -> (label instanceof EdgeLabel ? "cạnh '" : "đỉnh '") + label.name() + "'")
            .collect(Collectors.joining(", "));
    throw bad(
            "'%s' không có thuộc tính '%s'%s",
            labels.getFirst().name(), key, owners.isEmpty() ? "" : ". Thuộc tính này nằm ở " + owners);
}
```

- **Dòng 310.** [`SemanticChecker.isId`](#semanticcheckerisid): Tên này chỉ ID chứ không phải một thuộc tính: `~id` thì luôn vậy, còn `id` thì khi schema không có thuộc tính tên id. [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 313.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 316.** `concat` của `Stream`: nối hai dòng phần tử. [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 322.** `". Thuộc tính này nằm ở " + owners`: Lỗi nói luôn đáp án, để AI đọc xong viết lại đúng.

## `SemanticChecker.java`

*Lớp, 215 dòng, `query/cypher/check/SemanticChecker.java`.*

Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ. Nhờ vậy câu viết sai luôn được báo lỗi, kể cả khi đồ thị trống nên chẳng có dòng nào để chạy.

Đi khắp cây và kiểm trước khi chạy. *Scope* (phạm vi) là bảng "ở chỗ này đang có những biến nào, mỗi biến là gì".

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Expr`](#exprjava), [`Pattern`](#patternjava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 22
public final class SemanticChecker {
    private final Schema schema;

    public SemanticChecker(Schema schema) {
        this.schema = schema;
    }
```

- **Dòng 23.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `SemanticChecker.verify`

Kiểm tra một biểu thức không được chứa hàm gộp.

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2), [`SemanticChecker.verifyIfPresent`](#semanticcheckerverifyifpresent), [`SemanticChecker.properties`](#semanticcheckerproperties), [`ProjectionBuilder.build`](chay.md#projectionbuilderbuild), [`ProjectionBuilder.constant`](chay.md#projectionbuilderconstant), [`ProjectionBuilder.orderValue`](chay.md#projectionbuilderordervalue) và 5 chỗ khác.*

```java 30
public void verify(Expr expr, Map<String, VariableKind> scope) {
    verify(expr, scope, false);
}
```

### `SemanticChecker.verify (2)`

- `aggregates`: được dùng hàm gộp không

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify), [`SemanticChecker.verifyLabels`](#semanticcheckerverifylabels), [`ProjectionBuilder.columnsOf`](chay.md#projectionbuildercolumnsof), [`ProjectionBuilder.sortColumnsOf`](chay.md#projectionbuildersortcolumnsof).*

```java 35
public void verify(Expr expr, Map<String, VariableKind> scope, boolean aggregates) {
    switch (expr) {
        case Expr.Variable(String name) -> check(scope.containsKey(name), "Chưa có biến '%s'", name);
        case Expr.PropertyOf(Expr.Variable(String name), String key)
        when isElement(scope.get(name)) -> property(key);
        case Expr.HasLabel test -> verifyLabels(test, scope, aggregates);
        case Expr.Call call
        when AggregateCalls.isAggregate(call.function()) -> {
            check(
                    aggregates,
                    "Hàm gộp %s() chỉ dùng được trong WITH và RETURN, và không lồng vào nhau",
                    call.function());
            call.arguments().forEach(argument -> verify(argument, scope));
        }
        case Expr.Comprehension each -> {
            verify(each.list(), scope, aggregates);
            Map<String, VariableKind> inner = with(scope, each.variable());
            verifyIfPresent(each.where(), inner);
            verifyIfPresent(each.result(), inner);
        }
        case Expr.Quantified each -> {
            verify(each.list(), scope, aggregates);
            verify(each.where(), with(scope, each.variable()));
        }
        case Expr.Reduce reduce -> {
            verify(reduce.start(), scope, aggregates);
            verify(reduce.list(), scope, aggregates);
            verify(reduce.step(), with(with(scope, reduce.total()), reduce.variable()));
        }
        case Expr.Subquery subquery -> verifySubquery(subquery, scope);
        default ->
            expr.map(child -> {
                verify(child, scope, aggregates);
                return child;
            });
    }
}
```

- **Dòng 37.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 38.** `case Expr.PropertyOf(Expr.Variable(String name), String key)`: Mẫu lồng nhau của Java: vừa kiểm kiểu vừa lấy ra hai phần. Biến chắc chắn là đỉnh hay cạnh thì thuộc tính phải có trong schema.
- **Dòng 47.** Bên trong hàm gộp không được có hàm gộp nữa.
- **Dòng 51.** `[x IN list | x + 1]`: biến `x` chỉ tồn tại bên trong ngoặc.
- **Dòng 65.** `default ->`: Loại khác thì chỉ cần đi tiếp xuống các nút con.
- **Dòng 66.** [`Expr.map`](#exprmap): Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng `change`.

### `SemanticChecker.verifyIfPresent`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2), [`SemanticChecker.verifySubquery`](#semanticcheckerverifysubquery).*

```java 73
private void verifyIfPresent(Expr expr, Map<String, VariableKind> scope) {
    if (expr != null) {
        verify(expr, scope);
    }
}
```

### `SemanticChecker.verifyLabels`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2).*

```java 79
private void verifyLabels(Expr.HasLabel test, Map<String, VariableKind> scope, boolean aggregates) {
    verify(test.element(), scope, aggregates);
    VariableKind kind = test.element() instanceof Expr.Variable(String name) ? scope.get(name) : VariableKind.VALUE;
    test.labels().forEach(label -> label(label, kind));
}
```

### `SemanticChecker.verifySubquery`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2).*

```java 85
private void verifySubquery(Expr.Subquery subquery, Map<String, VariableKind> scope) {
    Map<String, VariableKind> inner = bind(subquery.patterns(), scope);
    if (subquery.ask() == Expr.Ask.PREDICATE || subquery.ask() == Expr.Ask.PATHS) {
        for (String name : inner.keySet()) {
            check(
                    scope.containsKey(name) || !Pattern.named(name),
                    "Chưa có biến '%s'. Mẫu viết trong biểu thức chỉ dùng biến đã có; đỉnh nào cũng được thì để "
                            + "trống (). Muốn lấy ra danh sách thì viết [(a)-[r]->(b) | r]",
                    name);
        }
    }
    verifyIfPresent(subquery.where(), inner);
    verifyIfPresent(subquery.result(), inner);
}
```

- **Dòng 86.** [`SemanticChecker.bind`](#semanticcheckerbind): Kiểm tra các mẫu cần tìm, và trả về mọi biến có được sau khi tìm thấy.

### `SemanticChecker.bind`

Kiểm tra các mẫu cần tìm, và trả về mọi biến có được sau khi tìm thấy.

Hai vòng: vòng đầu gom mọi biến của mẫu, vòng sau mới kiểm thuộc tính. Nhờ vậy `(a {tuoi: b.tuoi})--(b)` hợp lệ dù `b` viết sau.

*Ai gọi: [`SemanticChecker.verifySubquery`](#semanticcheckerverifysubquery), [`SemanticChecker.create`](#semanticcheckercreate), [`ReadClauseBuilder.buildMatch`](chay.md#readclausebuilderbuildmatch).*

```java 101
public Map<String, VariableKind> bind(List<Pattern> patterns, Map<String, VariableKind> scope) {
    Map<String, VariableKind> after = new LinkedHashMap<>(scope);
    Set<String> edges = new HashSet<>();
    for (Pattern pattern : patterns) {
        for (Pattern.Node node : pattern.nodes()) {
            node.labels().forEach(schema::vertexLabel);
            put(after, node.variable(), VariableKind.NODE);
        }
        for (Pattern.Edge edge : pattern.edges()) {
            edge.labels().forEach(schema::edgeLabel);
            check(
                    edges.add(edge.variable()),
                    "Cạnh '%s' được dùng hai lần trong cùng một lệnh tìm",
                    edge.variable());
            check(
                    !edge.many() || !scope.containsKey(edge.variable()),
                    "Đã có biến '%s', hãy đặt tên khác cho mẫu nhiều bước",
                    edge.variable());
            put(after, edge.variable(), edge.many() ? VariableKind.EDGES : VariableKind.EDGE);
        }
        if (pattern.variable() != null) {
            check(
                    !after.containsKey(pattern.variable()),
                    "Đã có biến '%s', hãy đặt tên khác cho đường đi",
                    pattern.variable());
            after.put(pattern.variable(), VariableKind.PATH);
        }
    }
    for (Pattern pattern : patterns) {
        pattern.nodes().forEach(node -> properties(node.properties(), after));
        pattern.edges().forEach(edge -> properties(edge.properties(), after));
    }
    return after;
}
```

- **Dòng 111.** `check(`: Luật của Cypher: trong một `MATCH`, một cạnh không được đi hai lần.

### `SemanticChecker.create`

Như `bind`, với các mẫu trong CREATE và MERGE: phải đủ thông tin để thêm được đỉnh và cạnh.

*Ai gọi: [`WriteClauseBuilder.buildCreate`](chay.md#writeclausebuilderbuildcreate), [`WriteClauseBuilder.buildMerge`](chay.md#writeclausebuilderbuildmerge).*

```java 137
public Map<String, VariableKind> create(List<Pattern> patterns, Map<String, VariableKind> scope, boolean merge) {
    Map<String, VariableKind> after = bind(patterns, scope);
    Set<String> known = new HashSet<>(scope.keySet());
    for (Pattern pattern : patterns) {
        String first = pattern.nodes().getFirst().variable();
        check(!pattern.edges().isEmpty() || !known.contains(first), "Đã có biến '%s'", first);
        for (Pattern.Node node : pattern.nodes()) {
            if (known.add(node.variable())) {
                check(node.labels().size() == 1, "Thêm đỉnh phải nói rõ một loại, ví dụ (n:`người`)");
            } else {
                check(
                        node.labels().isEmpty() && node.properties().isEmpty(),
                        "Biến '%s' đã có, không viết lại loại hay thuộc tính cho nó ở đây",
                        node.variable());
            }
        }
        for (Pattern.Edge edge : pattern.edges()) {
            check(known.add(edge.variable()), "Đã có biến '%s'", edge.variable());
            check(
                    edge.labels().size() == 1 && !edge.many(),
                    "Thêm cạnh phải nói rõ một loại và chỉ đi một bước, ví dụ -[:`quen`]->");
            check(merge || edge.direction() != Direction.BOTH, "Thêm cạnh phải nói rõ chiều: --> hoặc <--");
        }
    }
    return after;
}
```

- **Dòng 145.** Tìm thì được để trống loại, thêm thì không.

### `SemanticChecker.property`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2), [`SemanticChecker.properties`](#semanticcheckerproperties), [`WriteClauseBuilder.verify`](chay.md#writeclausebuilderverify).*

```java 164
public void property(String key) {
    if (!isId(schema, key) && !AlgorithmResults.isResult(key)) {
        schema.property(key);
    }
}
```

- **Dòng 165.** [`SemanticChecker.isId`](#semanticcheckerisid): Tên này chỉ ID chứ không phải một thuộc tính: `~id` thì luôn vậy, còn `id` thì khi schema không có thuộc tính tên id. [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.

### `SemanticChecker.isId`

Tên này chỉ ID chứ không phải một thuộc tính: `~id` thì luôn vậy, còn `id` thì khi schema không có thuộc tính tên id.

*Ai gọi: [`CypherSchemaCheck.check`](#cypherschemacheckcheck-2), [`SemanticChecker.property`](#semanticcheckerproperty), [`Evaluator.property`](gia-tri.md#evaluatorproperty), [`IndexHints.key`](ke-hoach.md#indexhintskey), [`WriteClauses.addVertex`](chay.md#writeclausesaddvertex), [`WriteClauses.update`](chay.md#writeclausesupdate).*

```java 174
public static boolean isId(Schema schema, String key) {
    return key.equals("~id")
            || key.equals("id")
                    && schema.properties().stream()
                            .noneMatch(property -> property.name().equals("id"));
}
```

- **Dòng 175.** `return key.equals("~id")`: `n.id` là ID, trừ khi người dùng thật sự có thuộc tính tên `id`.
- **Dòng 178.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `SemanticChecker.isElement`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2).*

```java 181
private static boolean isElement(VariableKind kind) {
    return kind != null && kind.isElement();
}
```

- **Dòng 182.** [`VariableKind.isElement`](#variablekindiselement): Biến này chắc chắn là một đỉnh hoặc một cạnh.

### `SemanticChecker.with`

*Ai gọi: [`SemanticChecker.verify`](#semanticcheckerverify-2).*

```java 185
private static Map<String, VariableKind> with(Map<String, VariableKind> scope, String name) {
    Map<String, VariableKind> more = new HashMap<>(scope);
    more.put(name, VariableKind.VALUE);
    return more;
}
```

### `SemanticChecker.put`

*Ai gọi: [`SemanticChecker.bind`](#semanticcheckerbind).*

```java 191
private static void put(Map<String, VariableKind> scope, String name, VariableKind kind) {
    VariableKind old = scope.put(name, kind);
    if (old != null && old != kind && old != VariableKind.VALUE) {
        throw bad("Biến '%s' đang là %s, không dùng làm %s được", name, old.text(), kind.text());
    }
}
```

### `SemanticChecker.properties`

*Ai gọi: [`SemanticChecker.bind`](#semanticcheckerbind).*

```java 198
private void properties(Map<String, Expr> properties, Map<String, VariableKind> scope) {
    properties.forEach((key, value) -> {
        property(key);
        verify(value, scope);
    });
}
```

### `SemanticChecker.label`

*Ai gọi: [`SemanticChecker.verifyLabels`](#semanticcheckerverifylabels).*

```java 205
private void label(String label, VariableKind kind) {
    if (kind == VariableKind.NODE) {
        schema.vertexLabel(label);
    } else if (kind == VariableKind.EDGE) {
        schema.edgeLabel(label);
    } else if (schema.vertexLabels().stream()
            .noneMatch(known -> known.name().equals(label))) {
        schema.edgeLabel(label);
    }
}
```

- **Dòng 210.** [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.

## `VariableKind.java`

*Enum, 26 dòng, `query/cypher/check/VariableKind.java`.*

Một biến của câu mang thứ gì, biết được trước khi chạy.

### Khai báo

```java 4
public enum VariableKind {
    NODE("đỉnh"),
    EDGE("cạnh"),
    EDGES("danh sách cạnh"),
    PATH("đường đi"),
    /** Chỉ biết là gì khi chạy. */
    VALUE("giá trị");

    private final String text;

    VariableKind(String text) {
        this.text = text;
    }
```

- **Dòng 5.** `NODE("đỉnh")`: Kiểu của biến, đủ để bắt lỗi "dùng cạnh làm đỉnh".

### `VariableKind.text`

*Ai gọi: [`SemanticChecker.put`](#semanticcheckerput).*

```java 18
String text() {
    return text;
}
```

### `VariableKind.isElement`

Biến này chắc chắn là một đỉnh hoặc một cạnh.

*Ai gọi: [`SemanticChecker.isElement`](#semanticcheckeriselement).*

```java 23
boolean isElement() {
    return this == NODE || this == EDGE;
}
```

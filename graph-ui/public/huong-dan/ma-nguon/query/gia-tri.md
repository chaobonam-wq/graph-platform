# Cypher: tính biểu thức và giá trị

Thuộc module [`query`](../query.md).

Trang này có 9 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Evaluator.java`](#evaluatorjava) | Lớp | Tính giá trị của biểu thức trên một dòng. |
| [`Functions.java`](#functionsjava) | Lớp | Các hàm có sẵn. |
| [`CypherValues.java`](#cyphervaluesjava) | Lớp | Quy tắc của Cypher về giá trị. |
| [`ExactSum.java`](#exactsumjava) | Lớp | Tổng của nhiều số mà không có sai số cộng dồn: cộng theo thứ tự nào, chia ra cho mấy luồng rồi ghép lại, cũng được đúng một kết quả. |
| [`Node.java`](#nodejava) | Lớp | Đỉnh trong lúc chạy câu. |
| [`QueryMemory.java`](#querymemoryjava) | Lớp | Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ. |
| [`Relationship.java`](#relationshipjava) | Lớp | Cạnh trong lúc chạy câu. |
| [`RetainedMemory.java`](#retainedmemoryjava) | Lớp | Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại. |
| [`Row.java`](#rowjava) | Record | Một dòng đang đi qua các mệnh đề: tên biến và giá trị. |

## `Evaluator.java`

*Lớp, 556 dòng, `query/cypher/eval/Evaluator.java`.*

Tính giá trị của biểu thức trên một dòng.

Tính một biểu thức trên một dòng: `a.tuoi + 1 > 18` với `a = An` thì ra đúng hay sai. Mẫu *Interpreter*: đi xuống cây, tính các nút con, ghép lại.

Đây là chỗ **nóng nhất** của cả module: mỗi dòng dữ liệu đi qua nó nhiều lần.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ChronoUnit` (đơn vị: ngày, giờ, giây).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch), `PatternSyntaxException` (mẫu viết sai).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`AlgorithmResults`](../graphdata/hop-dong.md#algorithmresultsjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Element`](../graphdata/kieu.md#elementjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`SemanticChecker`](cu-phap.md#semanticcheckerjava), [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava), [`PatternMatcher`](tim-mau.md#patternmatcherjava), [`ProfileMeter`](ke-hoach.md#profilemeterjava), [`Expr`](cu-phap.md#exprjava), [`Expr.Binary`](cu-phap.md#exprjava), [`CypherValues`](#cyphervaluesjava), [`Node`](#nodejava), [`QueryMemory`](#querymemoryjava), [`Relationship`](#relationshipjava), [`Row`](#rowjava), [`Path`](hop-dong.md#pathjava).

### Khai báo

```java 35
public final class Evaluator implements ExpressionEvaluator {
    private final LimitedGraphSession data;
    private final PatternMatcher patternMatcher;
    private final QueryMemory queryMemory;
    private final Map<String, Pattern> regexes = new HashMap<>();
    private int values;
    private final LocalDateTime now;
```

- **Dòng 35.** `implements`: [`ExpressionEvaluator`](tim-mau.md#expressionevaluatorjava) (Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu).
- **Dòng 36.** `data`: [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 37.** `patternMatcher`: [`PatternMatcher`](tim-mau.md#patternmatcherjava). Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của `MatchPlan`: thử một cách, đi tiếp, rồi quay lại thử cách khác (Backtracking).
- **Dòng 38.** `queryMemory`: [`QueryMemory`](#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 39.** `regexes`: bảng tra từ khóa ra giá trị.
- **Dòng 41.** `now`: ngày và giờ, không có múi giờ.

### `Evaluator (tạo)`

- `profileMeter`: đo từng bước, null là không cần

*Ai gọi: [`QueryContext.of`](chay.md#querycontextof).*

```java 44
public Evaluator(LimitedGraphSession data, ProfileMeter profileMeter) {
    this.data = data;
    this.queryMemory = new QueryMemory();
    this.now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
    this.patternMatcher = new PatternMatcher(data, this, profileMeter);
}
```

- **Dòng 45.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 46.** [`QueryMemory`](#querymemory-tạo): Cho luồng chính.
- **Dòng 47.** Giờ được chốt một lần cho cả câu. `datetime()` gọi ở dòng đầu và dòng cuối phải ra như nhau. `truncatedTo` của `LocalDateTime`: cắt bỏ phần nhỏ hơn đơn vị này. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.

### `Evaluator (tạo) (2)`

Cho một luồng giúp việc: cùng thời điểm và cùng kế hoạch với luồng chính, nhưng đọc dữ liệu bằng phần của mình.

*Ai gọi: [`QueryContext.forHelper`](chay.md#querycontextforhelper).*

```java 54
public Evaluator(Evaluator lead, LimitedGraphSession data, QueryMemory queryMemory) {
    this.data = data;
    this.queryMemory = queryMemory;
    this.now = lead.now;
    this.patternMatcher = new PatternMatcher(lead.patternMatcher, data, this);
}
```

- **Dòng 58.** [`PatternMatcher`](tim-mau.md#patternmatcher-tạo-2): Cho một luồng giúp việc.

### `Evaluator.matcher`

*Ai gọi: [`QueryContext.matcher`](chay.md#querycontextmatcher).*

```java 61
public PatternMatcher matcher() {
    return patternMatcher;
}
```

### `Evaluator.memory`

*Ai gọi: [`QueryContext.memory`](chay.md#querycontextmemory).*

```java 65
public QueryMemory memory() {
    return queryMemory;
}
```

### `Evaluator.test`

Điều kiện có đúng không. Null, tức là không biết, thì coi như không.

*Làm theo lời hứa của [`ExpressionEvaluator.test`](tim-mau.md#expressionevaluatorjava). Ai gọi: [`Evaluator.choose`](#evaluatorchoose), [`Evaluator.comprehend`](#evaluatorcomprehend), [`BranchRunner.children`](chay.md#branchrunnerchildren), [`ProjectionBuilder.filter`](chay.md#projectionbuilderfilter), [`ReadClauseBuilder.listNames`](chay.md#readclausebuilderlistnames), [`PatternMatcher.take`](tim-mau.md#patternmatchertake) và 2 chỗ khác.*

```java 70
@Override
public boolean test(Expr condition, Row row) {
    if (condition == null) {
        return true;
    }
    long mark = queryMemory.mark();
    boolean yes = Boolean.TRUE.equals(CypherValues.truth(value(condition, row)));
    queryMemory.back(mark);
    return yes;
}
```

- **Dòng 70.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 75.** [`QueryMemory.mark`](#querymemorymark): Đánh dấu lúc này, để sau đó `back` bỏ hết những gì được tạo ra từ đây.
- **Dòng 76.** `Boolean.TRUE.equals(`: Null và sai đều là "không đạt". Viết `== true` với `Boolean` null sẽ ném `NullPointerException`.

### `Evaluator.value`

*Làm theo lời hứa của [`ExpressionEvaluator.value`](tim-mau.md#expressionevaluatorjava). Ai gọi: [`Evaluator.test`](#evaluatortest), [`Evaluator.values`](#evaluatorvalues), [`Evaluator.values`](#evaluatorvalues-2), [`Evaluator.slice`](#evaluatorslice), [`Evaluator.projection`](#evaluatorprojection), [`Evaluator.binary`](#evaluatorbinary) và 18 chỗ khác.*

```java 81
@Override
public Object value(Expr expr, Row row) {
    data.budget().step();
    return switch (expr) {
        case Expr.Literal literal -> literal.value();
        case Expr.Variable variable -> row.get(variable.name());
        case Expr.PropertyOf property -> property(value(property.owner(), row), property.key());
        case Expr.Item item -> item(value(item.list(), row), value(item.index(), row));
        case Expr.Slice slice -> queryMemory.made(slice(slice, row));
        case Expr.HasLabel test -> hasLabel(value(test.element(), row), test.labels());
        case Expr.ListOf list -> queryMemory.made(values(list.items(), row));
        case Expr.MapOf map -> queryMemory.made(values(map.entries(), row));
        case Expr.Projection projection -> queryMemory.made(projection(projection, row));
        case Expr.UnaryOf unary -> unary(unary.operator(), value(unary.operand(), row));
        case Expr.BinaryOf binary -> queryMemory.made(binary(binary, row));
        case Expr.Call call -> queryMemory.made(call(call, row));
        case Expr.Case choice -> choose(choice, row);
        case Expr.Comprehension comprehension -> comprehend(comprehension, row);
        case Expr.Quantified quantified -> quantify(quantified, row);
        case Expr.Reduce reduce -> {
            List<?> items = CypherValues.list(value(reduce.list(), row));
            long mark = queryMemory.mark();
            Object total = value(reduce.start(), row);
            for (Object item : items) {
                total = queryMemory.back(
                        mark,
                        value(reduce.step(), row.with(reduce.total(), total).with(reduce.variable(), item)));
            }
            yield total;
        }
        case Expr.Subquery subquery -> queryMemory.made(patternMatcher.answer(subquery, row));
    };
}
```

- **Dòng 83.** `data.budget().step();`: Đếm việc và xem đã hết giờ chưa. Nhờ dòng này, câu tính toán nặng mà không đọc dữ liệu vẫn bị dừng đúng lúc.
- **Dòng 84.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 85.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 89.** [`QueryMemory.made`](#querymemorymade): Tính giá trị vừa tạo vào phần đang chiếm.
- **Dòng 100.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 101.** [`CypherValues.list`](#cyphervalueslist): Giá trị này phải là danh sách.
- **Dòng 104.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 105.** `total = queryMemory.back(`: Mỗi vòng bỏ giá trị cũ, chỉ giữ tổng mới.
- **Dòng 109.** `yield`: giá trị mà nhánh `switch` này cho ra.
- **Dòng 111.** [`PatternMatcher.answer`](tim-mau.md#patternmatcheranswer): Trả lời `EXISTS { … }`, `COUNT { … }`, `[(a)-->(b) | b.tên]`… cho một dòng.

### `Evaluator.values`

*Làm theo lời hứa của [`ExpressionEvaluator.values`](tim-mau.md#expressionevaluatorjava). Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.projection`](#evaluatorprojection), [`WriteClauses.values`](chay.md#writeclausesvalues), [`EdgeWalker.wantedProperties`](tim-mau.md#edgewalkerwantedproperties).*

```java 115
@Override
public Map<String, Object> values(Map<String, Expr> entries, Row row) {
    Map<String, Object> values = new LinkedHashMap<>();
    entries.forEach((key, value) -> values.put(key, value(value, row)));
    return values;
}
```

- **Dòng 118.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.

### `Evaluator.values (2)`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.call`](#evaluatorcall).*

```java 122
private List<Object> values(List<Expr> items, Row row) {
    List<Object> values = new ArrayList<>();
    for (Expr item : items) {
        values.add(value(item, row));
    }
    return values;
}
```

### `Evaluator.property`

*Làm theo lời hứa của [`ExpressionEvaluator.property`](tim-mau.md#expressionevaluatorjava). Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.projection`](#evaluatorprojection), [`EdgeWalker.matches`](tim-mau.md#edgewalkermatches).*

```java 130
@Override
public Object property(Object owner, String key) {
    return switch (owner) {
        case null -> null;
        case Node node -> SemanticChecker.isId(data.schema(), key) ? node.id() : stored(node.read(data), key);
        case Relationship relationship ->
            SemanticChecker.isId(data.schema(), key)
                    ? relationship.id().toString()
                    : stored(relationship.read(data), key);
        case Map<?, ?> map -> map.get(key);
        case LocalDateTime time ->
            (long)
                    switch (key) {
                        case "year" -> time.getYear();
                        case "month" -> time.getMonthValue();
                        case "day" -> time.getDayOfMonth();
                        case "hour" -> time.getHour();
                        case "minute" -> time.getMinute();
                        case "second" -> time.getSecond();
                        case "millisecond" -> time.getNano() / 1_000_000;
                        case "dayOfWeek" -> time.getDayOfWeek().getValue();
                        default -> throw bad("Ngày giờ không có phần '%s'", key);
                    };
        default -> throw bad("Không lấy được '.%s' từ %s", key, CypherValues.describe(owner));
    };
}
```

- **Dòng 134.** Lúc này mới thật sự đọc đỉnh từ kho. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 153.** Ví dụ `5.ten`.

### `Evaluator.stored`

*Ai gọi: [`Evaluator.property`](#evaluatorproperty).*

```java 157
private Object stored(Element element, String key) {
    // Thuộc tính chưa khai báo thì gần như chắc chắn là gõ sai tên, nên báo lỗi thay vì trả về null.
    if (!AlgorithmResults.isResult(key)) {
        data.schema().property(key);
    }
    return CypherValues.of(element.properties().get(key));
}
```

- **Dòng 159.** [`AlgorithmResults.isResult`](../graphdata/hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 162.** [`CypherValues.of`](#cyphervaluesof): Đổi giá trị đang lưu hoặc được gửi lên về kiểu của Cypher, vốn chỉ có một kiểu số nguyên và một kiểu số thực. [`Element.properties`](../graphdata/kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.

### `Evaluator.item`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 165
private Object item(Object list, Object index) {
    if (list == null || index == null) {
        return null;
    }
    if (list instanceof List<?> items && index instanceof Long at) {
        long real = at < 0 ? at + items.size() : at;
        return real < 0 || real >= items.size() ? null : items.get((int) real);
    }
    if (list instanceof Map<?, ?> map && index instanceof String key) {
        return map.get(key);
    }
    if ((list instanceof Node || list instanceof Relationship) && index instanceof String key) {
        return properties(list).get(key);
    }
    throw bad("Không lấy được phần tử %s của %s", CypherValues.describe(index), CypherValues.describe(list));
}
```

- **Dòng 169.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 170.** `long real = at < 0 ? at + items.size() : at;`: `list[-1]` là phần tử cuối.

### `Evaluator.slice`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 182
private Object slice(Expr.Slice slice, Row row) {
    Object list = value(slice.list(), row);
    Object from = slice.from() == null ? (Object) 0L : value(slice.from(), row);
    Object to = slice.to() == null ? (Object) Long.MAX_VALUE : value(slice.to(), row);
    if (list == null || from == null || to == null) {
        return null;
    }
    if (!(list instanceof List<?> items) || !(from instanceof Long first) || !(to instanceof Long last)) {
        throw bad(
                "Không cắt được %s từ %s tới %s",
                CypherValues.describe(list), CypherValues.describe(from), CypherValues.describe(to));
    }
    long start = Math.clamp(first < 0 ? first + items.size() : first, 0, items.size());
    long end = Math.clamp(last < 0 ? last + items.size() : last, start, Math.max(start, items.size()));
    return items.subList((int) start, (int) end);
}
```

- **Dòng 194.** `clamp` của `Math`: ép số vào giữa hai mốc.
- **Dòng 195.** `max` của `Math`: lấy số lớn hơn.
- **Dòng 196.** `items.subList((int) start, (int) end)`: Không chép danh sách, chỉ là cái nhìn vào một đoạn. `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `Evaluator.hasLabel`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 199
private Boolean hasLabel(Object element, List<String> labels) {
    return switch (element) {
        case null -> null;
        case Node node -> labels.contains(node.label());
        case Relationship relationship ->
            labels.contains(relationship.label())
                    || labels.contains(
                            data.schema().edgeLabel(relationship.label()).parentLabel());
        default -> throw bad("Chỉ đỉnh và cạnh mới có loại, còn đây là %s", CypherValues.describe(element));
    };
}
```

### `Evaluator.projection`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 211
private Object projection(Expr.Projection projection, Row row) {
    Object owner = value(projection.owner(), row);
    if (owner == null) {
        return null;
    }
    Map<String, Object> picked = new LinkedHashMap<>();
    if (projection.all()) {
        picked.putAll(properties(owner));
    }
    projection.keys().forEach(key -> picked.put(key, property(owner, key)));
    picked.putAll(values(projection.entries(), row));
    return picked;
}
```

- **Dòng 220.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `Evaluator.properties`

Trả lời `properties(n)`, và cũng dùng khi viết `SET n = m`.

*Ai gọi: [`Evaluator.item`](#evaluatoritem), [`Evaluator.projection`](#evaluatorprojection), [`Evaluator.call`](#evaluatorcall), [`WriteClauses.changesOf`](chay.md#writeclauseschangesof).*

```java 225
public Map<String, Object> properties(Object owner) {
    Map<?, ?> from = switch (owner) {
        case Node node -> node.read(data).properties();
        case Relationship relationship -> relationship.read(data).properties();
        case Map<?, ?> map -> map;
        case null, default ->
            throw bad("Cần đỉnh, cạnh hoặc Map, nhưng lại nhận được %s", CypherValues.describe(owner));
    };
    Map<String, Object> properties = new LinkedHashMap<>();
    from.forEach((key, item) -> properties.put((String) key, CypherValues.of(item)));
    return properties;
}
```

- **Dòng 227.** `case Node node -> node.read(data).properties();`: `Node` chỉ mang ID. Tới lúc cần mới đọc thuộc tính từ đĩa.
- **Dòng 230.** `case null, default`: Gộp hai trường hợp: `null` và mọi loại khác đều là dùng sai.
- **Dòng 234.** `CypherValues.of(item)`: Đổi giá trị của Java sang kiểu của Cypher, ví dụ mọi số nguyên thành `Long`.

### `Evaluator.unary`

Phép tính có **một** vế.

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.binary`](#evaluatorbinary).*

```java 238
private static Object unary(Expr.Unary operator, Object value) {
    return switch (operator) {
        case IS_NULL -> value == null;
        case IS_NOT_NULL -> value != null;
        case NOT -> value == null ? null : (Object) !CypherValues.truth(value);
        case NEGATE ->
            switch (value) {
                case null -> null;
                case Long whole -> exact(() -> Math.negateExact(whole));
                case Double real -> -real;
                default -> throw bad("Không đổi dấu được %s", CypherValues.describe(value));
            };
    };
}
```

- **Dòng 242.** `case NOT -> value == null ? null`: Không biết thì phủ định vẫn là không biết. SQL cũng vậy.
- **Dòng 246.** `exact(() -> Math.negateExact(whole))`: Số nhỏ nhất của `Long` đổi dấu thì không chứa nổi. `negateExact` báo lỗi thay vì âm thầm ra số sai.

### `Evaluator.and`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 257
private static Boolean and(Boolean left, Boolean right) {
    if (Boolean.FALSE.equals(left) || Boolean.FALSE.equals(right)) {
        return false;
    }
    return left == null || right == null ? null : Boolean.TRUE;
}
```

### `Evaluator.or`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 264
private static Boolean or(Boolean left, Boolean right) {
    if (Boolean.TRUE.equals(left) || Boolean.TRUE.equals(right)) {
        return true;
    }
    return left == null || right == null ? null : Boolean.FALSE;
}
```

### `Evaluator.xor`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 271
private static Boolean xor(Boolean left, Boolean right) {
    return left == null || right == null ? null : Boolean.valueOf(!left.equals(right));
}
```

### `Evaluator.binary`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 275
private Object binary(Expr.BinaryOf binary, Row row) {
    Object left = value(binary.left(), row);
    // Vế trái đã quyết định được kết quả thì không tính vế phải.
    if (binary.operator() == Binary.AND && Boolean.FALSE.equals(left)) {
        return false;
    }
    if (binary.operator() == Binary.OR && Boolean.TRUE.equals(left)) {
        return true;
    }
    Object right = value(binary.right(), row);
    return switch (binary.operator()) {
        case AND -> and(CypherValues.truth(left), CypherValues.truth(right));
        case OR -> or(CypherValues.truth(left), CypherValues.truth(right));
        case XOR -> xor(CypherValues.truth(left), CypherValues.truth(right));
        case EQ -> CypherValues.equal(left, right);
        case NEQ -> unary(Expr.Unary.NOT, CypherValues.equal(left, right));
        case LT -> compared(left, right, sign -> sign < 0);
        case LTE -> compared(left, right, sign -> sign <= 0);
        case GT -> compared(left, right, sign -> sign > 0);
        case GTE -> compared(left, right, sign -> sign >= 0);
        case STARTS_WITH -> left instanceof String a && right instanceof String b ? (Object) a.startsWith(b) : null;
        case ENDS_WITH -> left instanceof String a && right instanceof String b ? (Object) a.endsWith(b) : null;
        case CONTAINS -> left instanceof String a && right instanceof String b ? (Object) a.contains(b) : null;
        case REGEX ->
            left instanceof String a && right instanceof String b
                    ? (Object) regex(b).matcher(new Watched(a)).matches()
                    : null;
        case IN -> contains(right, left);
        case ADD, SUBTRACT, MULTIPLY, DIVIDE, MODULO, POWER ->
            left == null || right == null ? null : calculate(binary.operator(), left, right);
    };
}
```

- **Dòng 278.** `x <> 0 AND 10 / x > 2`: vế trái sai thì không được tính vế phải, nếu không sẽ chia cho 0.
- **Dòng 300.** `regex(b).matcher(new Watched(a)).matches()`: Xem [`Evaluator.Watched`](#evaluatorjava). `matches` của `Matcher`: cả đoạn có khớp mẫu không. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

### `Evaluator.compared`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 308
private static Object compared(Object left, Object right, java.util.function.IntPredicate wanted) {
    Integer sign = CypherValues.compare(left, right);
    return sign == null ? null : (Object) wanted.test(sign);
}
```

- **Dòng 309.** [`CypherValues.compare`](#cyphervaluescompare): Âm, 0 hay dương như thường lệ, hoặc null nếu hai giá trị này không so lớn nhỏ được với nhau.

### `Evaluator.contains`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 313
private static Object contains(Object list, Object wanted) {
    if (list == null) {
        return null;
    }
    boolean unknown = false;
    for (Object item : CypherValues.list(list)) {
        Boolean same = CypherValues.equal(item, wanted);
        if (Boolean.TRUE.equals(same)) {
            return true;
        }
        unknown |= same == null;
    }
    return unknown ? null : (Object) false;
}
```

- **Dòng 325.** `return unknown ? null : (Object) false;`: `3 IN [1, null]`: chưa thấy 3, nhưng có một phần tử không biết là gì, nên trả lời "không biết".

### `Evaluator.calculate`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 328
private static Object calculate(Binary operator, Object left, Object right) {
    if (operator == Binary.ADD) {
        if (left instanceof List<?> a) {
            return Functions.join(a, right instanceof List<?> b ? b : List.of(right));
        }
        if (right instanceof List<?> b) {
            return Functions.join(List.of(left), b);
        }
        if (left instanceof String || right instanceof String) {
            return Functions.join(CypherValues.text(left), CypherValues.text(right));
        }
    }
    if (!(left instanceof Number a) || !(right instanceof Number b)) {
        throw bad("Không tính được giữa %s và %s", CypherValues.describe(left), CypherValues.describe(right));
    }
    if (left instanceof Long x && right instanceof Long y && operator != Binary.POWER) {
        if (y == 0 && (operator == Binary.DIVIDE || operator == Binary.MODULO)) {
            throw bad("Không chia được cho 0");
        }
        return exact(() -> switch (operator) {
            case ADD -> Math.addExact(x, y);
            case SUBTRACT -> Math.subtractExact(x, y);
            case MULTIPLY -> Math.multiplyExact(x, y);
            case DIVIDE -> Math.divideExact(x, y);
            default -> x % y;
        });
    }
    double x = a.doubleValue();
    double y = b.doubleValue();
    return switch (operator) {
        case ADD -> x + y;
        case SUBTRACT -> x - y;
        case MULTIPLY -> x * y;
        case DIVIDE -> x / y;
        case MODULO -> x % y;
        default -> Math.pow(x, y);
    };
}
```

- **Dòng 331.** `of` của `List`: danh sách ghi sẵn, không sửa được.
- **Dòng 337.** [`CypherValues.text`](#cyphervaluestext): Dạng chữ của một giá trị.
- **Dòng 344.** Chỉ với số nguyên. Số thực chia 0 ra vô cực, đúng chuẩn.
- **Dòng 348.** `Math.addExact(x, y)`: Phép cộng thường của Java khi tràn thì lẳng lặng ra số âm. Hàm này ném lỗi.

### `Evaluator.exact`

*Ai gọi: [`Evaluator.unary`](#evaluatorunary), [`Evaluator.calculate`](#evaluatorcalculate).*

```java 367
static Long exact(java.util.function.Supplier<Long> calculation) {
    try {
        return calculation.get();
    } catch (ArithmeticException e) {
        throw bad("Kết quả vượt quá khoảng của số nguyên");
    }
}
```

- **Dòng 370.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `Evaluator.call`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 375
private Object call(Expr.Call call, Row row) {
    if (call.function().equals("coalesce")) {
        for (Expr argument : call.arguments()) {
            Object value = value(argument, row);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
    if (call.function().equals("search")) {
        Expr.PropertyOf property = (Expr.PropertyOf) call.arguments().getFirst();
        Object owner = value(property.owner(), row);
        Object words = value(call.arguments().getLast(), row);
        if (owner == null || words == null) {
            return null;
        }
        Element element = elementOf(owner);
        if (element == null || !(words instanceof String)) {
            throw bad("Hàm search() cần thuộc tính của đỉnh hoặc cạnh, và các từ cần tìm");
        }
        return data.matches(element, new Condition(property.key(), Operator.SEARCH, words));
    }
    List<Object> arguments = values(call.arguments(), row);
    if (call.function().equals("properties") || call.function().equals("keys")) {
        arguments.replaceAll(
                value -> value instanceof Node || value instanceof Relationship ? properties(value) : value);
    }
    return Functions.call(call.function(), arguments, now);
}
```

- **Dòng 376.** `if (call.function().equals("coalesce")) {`: Lấy giá trị đầu tiên khác null. Xử lý riêng vì không được tính những giá trị phía sau.
- **Dòng 386.** `getFirst` của `List`: phần tử đầu.
- **Dòng 388.** `getLast` của `List`: phần tử cuối.
- **Dòng 396.** Dùng đúng cách tách từ của chỉ mục, nên có chỉ mục hay không cũng ra cùng kết quả.

### `Evaluator.choose`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 406
private Object choose(Expr.Case choice, Row row) {
    Object subject = choice.subject() == null ? null : value(choice.subject(), row);
    for (Expr.When branch : choice.branches()) {
        boolean chosen = choice.subject() == null
                ? test(branch.condition(), row)
                : Boolean.TRUE.equals(CypherValues.equal(subject, value(branch.condition(), row)));
        if (chosen) {
            return value(branch.result(), row);
        }
    }
    return choice.otherwise() == null ? null : value(choice.otherwise(), row);
}
```

- **Dòng 410.** [`Evaluator.test`](#evaluatortest): Điều kiện có đúng không.

### `Evaluator.comprehend`

Tính `[x IN danh_sách WHERE x > 2 | x * 10]`.

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 419
private Object comprehend(Expr.Comprehension comprehension, Row row) {
    Object list = value(comprehension.list(), row);
    if (list == null) {
        return null;
    }
    List<Object> results = new ArrayList<>();
    for (Object item : CypherValues.list(list)) {
        Row inner = row.with(comprehension.variable(), item);
        if (test(comprehension.where(), inner)) {
            long mark = queryMemory.mark();
            results.add(
                    comprehension.result() == null
                            ? item
                            : queryMemory.back(mark, value(comprehension.result(), inner)));
        }
    }
    return queryMemory.made(results);
}
```

- **Dòng 421.** `if (list == null) {`: Danh sách không biết thì kết quả cũng không biết.
- **Dòng 426.** `Row inner = row.with(comprehension.variable(), item);`: Dòng mới có thêm biến `x`. Dòng cũ không đổi.
- **Dòng 428.** `long mark = queryMemory.mark();`: Đánh dấu sổ bộ nhớ, tính xong một phần tử thì trả lại phần đồ tạm, chỉ giữ phần của kết quả.
- **Dòng 430.** `comprehension.result() == null`: Không có phần sau dấu `|` thì lấy nguyên phần tử.

### `Evaluator.quantify`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue).*

```java 438
private Object quantify(Expr.Quantified quantified, Row row) {
    Object list = value(quantified.list(), row);
    if (list == null) {
        return null;
    }
    int yes = 0;
    int no = 0;
    int unknown = 0;
    for (Object item : CypherValues.list(list)) {
        long mark = queryMemory.mark();
        Boolean answer = CypherValues.truth(value(quantified.where(), row.with(quantified.variable(), item)));
        queryMemory.back(mark);
        if (answer == null) {
            unknown++;
        } else if (answer) {
            yes++;
        } else {
            no++;
        }
    }
    return switch (quantified.quantifier()) {
        case ALL -> settled(no > 0, false, unknown, true);
        case ANY -> settled(yes > 0, true, unknown, false);
        case NONE -> settled(yes > 0, false, unknown, true);
        case SINGLE -> settled(yes > 1, false, unknown, yes == 1);
    };
}
```

- **Dòng 459.** `case ALL -> settled(no > 0, false, unknown, true);`: Ép về `Object` để Java không tự đổi null thành `boolean` và ném lỗi. Bẫy của toán tử `? :` khi trộn `Boolean` với `boolean`.

### `Evaluator.settled`

- `certain`: đã đủ để kết luận, dù còn phần tử không biết đúng sai
- `conclusion`: kết luận khi đó
- `otherwise`: câu trả lời khi mọi phần tử đều biết đúng sai

*Ai gọi: [`Evaluator.quantify`](#evaluatorquantify).*

```java 471
private static Boolean settled(boolean certain, boolean conclusion, int unknown, boolean otherwise) {
    if (certain) {
        return conclusion;
    }
    return unknown > 0 ? null : Boolean.valueOf(otherwise);
}
```

### `Evaluator.elementOf`

- Trả về: null nếu đó không phải đỉnh hay cạnh

*Ai gọi: [`Evaluator.call`](#evaluatorcall).*

```java 479
private Element elementOf(Object value) {
    return switch (value) {
        case Node node -> node.read(data);
        case Relationship relationship -> relationship.read(data);
        case null, default -> null;
    };
}
```

### `Evaluator.regex`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary).*

```java 487
private Pattern regex(String expression) {
    return regexes.computeIfAbsent(expression, text -> {
        try {
            return Pattern.compile(text);
        } catch (PatternSyntaxException e) {
            throw bad("Biểu thức chính quy '%s' viết sai: %s", text, e.getDescription());
        }
    });
}
```

- **Dòng 488.** `regexes.computeIfAbsent(expression, text -> {`: Dịch biểu thức chính quy tốn hơn chạy nó. Dịch một lần dùng cho mọi dòng. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.
- **Dòng 490.** `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `Evaluator.plain`

Đổi giá trị sang kiểu mà kết quả của câu được phép có.

*Ai gọi: [`Evaluator.plain`](#evaluatorplain-2), [`Interpreter.sendRow`](chay.md#interpretersendrow).*

```java 498
public Object plain(Object value) {
    data.budget().step();
    check(++values <= CypherValues.LONGEST, "Kết quả có hơn %d giá trị, hãy thu hẹp câu hỏi", CypherValues.LONGEST);
    return switch (value) {
        case Node node -> node.read(data);
        case Relationship relationship -> relationship.read(data);
        case Path path -> new Path(plain(path.steps()));
        case String text -> {
            queryMemory.keep(QueryMemory.size(text));
            yield text;
        }
        case List<?> items -> plain(items);
        case Map<?, ?> map -> {
            Map<String, Object> plain = new LinkedHashMap<>();
            map.forEach((key, item) -> plain.put((String) key, plain(item)));
            yield plain;
        }
        case null, default -> value;
    };
}
```

- **Dòng 500.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 506.** [`QueryMemory.size`](#querymemorysize): Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong.

### `Evaluator.plain (2)`

*Ai gọi: [`Evaluator.plain`](#evaluatorplain).*

```java 519
private List<Object> plain(List<?> items) {
    List<Object> plain = new ArrayList<>(items.size());
    for (Object item : items) {
        plain.add(plain(item));
    }
    return Collections.unmodifiableList(plain);
}
```

- **Dòng 522.** [`Evaluator.plain`](#evaluatorplain): Đổi giá trị sang kiểu mà kết quả của câu được phép có.

### `Evaluator.Watched`

Chuỗi có tính giờ mỗi lần bị đọc, vì vài biểu thức chính quy có thể chạy gần như mãi mãi.

Một biểu thức như `(a+)+b` trên chuỗi cố tình viết xấu có thể chạy gần như mãi mãi. Lỗi này tên là *ReDoS*. Java không cho đặt giờ khi so khớp, nhưng nó lấy từng ký tự qua `charAt`, nên chen việc kiểm tra giờ vào đó.

```java 528
private final class Watched implements CharSequence {
    private final CharSequence text;

    Watched(CharSequence text) {
        this.text = text;
    }
```

- **Dòng 528.** `implements`: `CharSequence`.

### `Evaluator.Watched.charAt`

*Ai gọi: thư viện, qua `CharSequence.charAt`.*

```java 535
@Override
public char charAt(int index) {
    data.budget().step();
    return text.charAt(index);
}
```

### `Evaluator.Watched.length`

*Ai gọi: thư viện, qua `CharSequence.length`.*

```java 541
@Override
public int length() {
    return text.length();
}
```

### `Evaluator.Watched.subSequence`

*Ai gọi: thư viện, qua `CharSequence.subSequence`.*

```java 546
@Override
public CharSequence subSequence(int start, int end) {
    return new Watched(text.subSequence(start, end));
}
```

### `Evaluator.Watched.toString`

*Ai gọi: [`DocumentIndex.split`](../ai/tai-lieu.md#documentindexsplit), [`WordTokenizer.of`](../shared/chung.md#wordtokenizerof).*

```java 551
@Override
public String toString() {
    return text.toString();
}
```

## `Functions.java`

*Lớp, 305 dòng, `query/cypher/eval/Functions.java`.*

Các hàm có sẵn. Trừ coalesce, hàm nào nhận một đối số null thì trả về null.

Bảng các hàm có sẵn. **Thêm hàm mới là thêm một dòng** trong khối `static`: tên viết thường, ít nhất và nhiều nhất mấy đối số, thân hàm.

Chữ trong mã trông rối vì ép kiểu nhiều. Đó là chủ ý: ép sai thì Java ném `ClassCastException`, và [`Functions.call`](#functionscall) đổi nó thành câu báo lỗi. Mỗi hàm khỏi phải tự kiểm kiểu.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneId` (tên múi giờ).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `ThreadLocalRandom` (ngẫu nhiên riêng cho từng luồng).
- Hàm truyền như giá trị: `DoubleUnaryOperator` (số thực vào, số thực ra), `Function` (một vào, một ra), `UnaryOperator` (vào và ra cùng kiểu).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).

**Dùng của dự án:** [`AggregateCalls`](cu-phap.md#aggregatecallsjava), [`Expr`](cu-phap.md#exprjava), [`Token`](cu-phap.md#tokenjava), [`CypherValues`](#cyphervaluesjava), [`Node`](#nodejava), [`Relationship`](#relationshipjava), [`Path`](hop-dong.md#pathjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 31
public final class Functions {
    /**
     * Các dấu cộng đôi là để không thử lại: thiếu chúng thì một chuỗi toàn chữ số dài 100.000 ký tự chạy hơn một phút.
     */
    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d++(\\.\\d*+)?|\\.\\d++)([eE][+-]?\\d++)?");
```

- **Dòng 35.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `Functions.Definition`

```java 37
private record Definition(int least, int most, Function<List<Object>, Object> body) {}
```

- **Dòng 37.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Functions.verify`

Kiểm tra tên hàm và số đối số ngay khi đọc câu.

Chạy lúc **đọc câu**, trước khi chạy. Sai tên hàm ở dòng cuối cũng được báo ngay.

*Ai gọi: [`CypherEngine.parsed`](cu-phap.md#cypherengineparsed).*

```java 164
public static void verify(Token at, String name, boolean distinct, List<Expr> arguments) {
    if (AggregateCalls.isAggregate(name)) {
        if (arguments.size() != 1) {
            throw at.wrong("hàm %s() cần đúng một giá trị", name);
        }
        return;
    }
    if (distinct) {
        throw at.wrong("chỉ dùng DISTINCT được trong các hàm gộp như count, collect");
    }
    if (name.equals("search")) {
        if (arguments.size() != 2 || !(arguments.getFirst() instanceof Expr.PropertyOf)) {
            throw at.wrong("hàm search() cần một thuộc tính và các từ cần tìm, ví dụ search(n.tên, 'nguyễn')");
        }
        return;
    }
    if (name.equals("coalesce")) {
        if (arguments.isEmpty()) {
            throw at.wrong("hàm coalesce() cần ít nhất một giá trị");
        }
        return;
    }
    Definition function = ALL.get(name);
    if (function == null) {
        throw at.wrong("không có hàm %s()%s", name, Names.hint(name, ALL.keySet()));
    }
    if (arguments.size() < function.least || arguments.size() > function.most) {
        throw at.wrong(
                "hàm %s() cần %s giá trị, nhưng nhận được %d",
                name,
                function.least == function.most ? "" + function.least : function.least + " tới " + function.most,
                arguments.size());
    }
}
```

- **Dòng 188.** `Names.hint(name, ALL.keySet())`: Gõ `toLowr` thì gợi ý `tolower`.

### `Functions.call`

*Ai gọi: [`Evaluator.call`](#evaluatorcall).*

```java 199
static Object call(String name, List<Object> arguments, LocalDateTime now) {
    if (arguments.contains(null)) {
        return null;
    }
    try {
        return ALL.get(name).body.apply(arguments.isEmpty() ? List.of(now) : arguments);
    } catch (ClassCastException e) {
        throw bad(
                "Hàm %s() không dùng được với %s",
                name,
                String.join(
                        ", ", arguments.stream().map(CypherValues::describe).toList()));
    } catch (ArithmeticException e) {
        throw bad("Hàm %s() cho kết quả vượt quá khoảng của số nguyên", name);
    }
}
```

- **Dòng 200.** `if (arguments.contains(null)) {`: Luật chung của Cypher, viết một lần cho mọi hàm.
- **Dòng 209.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.
- **Dòng 210.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`CypherValues.describe`](#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `Functions.join`

*Ai gọi: [`Evaluator.calculate`](#evaluatorcalculate).*

```java 216
static List<Object> join(List<?> first, List<?> second) {
    check(
            first.size() + second.size() <= CypherValues.LONGEST,
            "Danh sách dài hơn %d phần tử",
            CypherValues.LONGEST);
    List<Object> all = new ArrayList<>(first);
    all.addAll(second);
    return all;
}
```

- **Dòng 217.** `check(`: `reduce` mà mỗi vòng nhân đôi danh sách thì 40 vòng là hết bộ nhớ. Chặn trước khi tạo.

### `Functions.join (2)`

*Ai gọi: [`Evaluator.calculate`](#evaluatorcalculate).*

```java 226
static String join(String first, String second) {
    check(first.length() + second.length() <= CypherValues.LONGEST, "Chuỗi dài hơn %d ký tự", CypherValues.LONGEST);
    return first + second;
}
```

- **Dòng 227.** `check(`: `reduce` mà mỗi vòng nhân đôi danh sách thì 40 vòng là hết bộ nhớ. Chặn trước khi tạo.

### `Functions.define`

*Ai gọi: [`Functions`](#functionsjava), [`Functions.one`](#functionsone).*

```java 231
private static void define(String name, int least, int most, Function<List<Object>, Object> body) {
    ALL.put(name, new Definition(least, most, body));
}
```

### `Functions.one`

*Ai gọi: [`Functions`](#functionsjava), [`Functions.text`](#functionstext), [`Functions.math`](#functionsmath).*

```java 235
private static void one(String name, UnaryOperator<Object> body) {
    define(name, 1, 1, arguments -> body.apply(arguments.getFirst()));
}
```

### `Functions.text`

*Ai gọi: [`Functions`](#functionsjava).*

```java 239
private static void text(String name, UnaryOperator<String> body) {
    one(name, value -> body.apply((String) value));
}
```

### `Functions.math`

*Ai gọi: [`Functions`](#functionsjava).*

```java 243
private static void math(String name, DoubleUnaryOperator body) {
    one(name, value -> body.applyAsDouble(((Number) value).doubleValue()));
}
```

### `Functions.range`

*Ai gọi: [`Functions`](#functionsjava).*

```java 247
private static List<Object> range(long from, long to, long step) {
    check(step != 0, "Bước nhảy của range() không được bằng 0");
    double size = Math.floor(((double) to - from) / step) + 1;
    check(size <= CypherValues.LONGEST, "range() tạo ra nhiều hơn %d số", CypherValues.LONGEST);
    List<Object> numbers = new ArrayList<>();
    for (long i = 0; i < size; i++) {
        numbers.add(from + i * step);
    }
    return numbers;
}
```

- **Dòng 249.** `double size = Math.floor(((double) to - from) / step) + 1;`: Tính trước độ dài bằng số thực để không bị tràn.

### `Functions.integer`

*Ai gọi: [`Functions`](#functionsjava).*

```java 258
private static Object integer(Object value) {
    if (value instanceof Boolean flag) {
        return flag ? 1L : 0L;
    }
    if (value instanceof Long) {
        return value;
    }
    Object number = value instanceof String ? real(value) : value;
    if (value instanceof String text && text.strip().matches("[+-]?\\d{1,18}")) {
        return Long.valueOf(text.strip());
    }
    return number == null || Double.isNaN((Double) number) ? null : (Object) ((Double) number).longValue();
}
```

- **Dòng 266.** `text.strip().matches("[+-]?\\d{1,18}")`: Số nguyên dài thì không đi qua số thực, vì sẽ mất các chữ số cuối. `matches` của `String`: cả chuỗi có đúng mẫu không. `strip` của `String`: bỏ dấu cách ở hai đầu.

### `Functions.real`

*Ai gọi: [`Functions`](#functionsjava), [`Functions.integer`](#functionsinteger).*

```java 272
private static Object real(Object value) {
    if (value instanceof Number number) {
        return number.doubleValue();
    }
    String text = ((String) value).strip();
    return NUMBER.matcher(text).matches() ? Double.valueOf(text) : null;
}
```

### `Functions.cut`

*Ai gọi: [`Functions`](#functionsjava).*

```java 280
private static String cut(String text, long start, long length) {
    check(start >= 0 && length >= 0, "Vị trí và độ dài khi cắt chuỗi không được âm");
    int from = (int) Math.min(start, text.length());
    return text.substring(from, (int) (from + Math.min(length, text.length() - from)));
}
```

- **Dòng 282.** `min` của `Math`: lấy số nhỏ hơn.

### `Functions.replace`

*Ai gọi: [`Functions`](#functionsjava).*

```java 286
private static String replace(String text, String old, String now) {
    if (old.isEmpty()) {
        return text;
    }
    long times = Arrays.stream(text.split(Pattern.quote(old), -1)).count() - 1;
    check(
            text.length() + times * (now.length() - old.length()) <= CypherValues.LONGEST,
            "Chuỗi dài hơn %d ký tự",
            CypherValues.LONGEST);
    return text.replace(old, now);
}
```

- **Dòng 290.** `count` của `Stream`: đếm. `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách. `quote` của `Pattern`: coi các ký tự đặc biệt như chữ thường.
- **Dòng 291.** `check(`: Tính độ dài kết quả **trước** khi tạo ra nó.

### `Functions.time`

*Ai gọi: [`Functions`](#functionsjava).*

```java 298
private static LocalDateTime time(Object value) {
    LocalDateTime time = CypherValues.date(value);
    if (time == null) {
        throw new ClassCastException();
    }
    return time;
}
```

- **Dòng 299.** [`CypherValues.date`](#cyphervaluesdate): Ngày giờ viết dưới dạng chữ cũng so được với thuộc tính ngày giờ.
- **Dòng 300.** `if (time == null) {`: Cố ý ném đúng loại lỗi mà [`Functions.call`](#functionscall) chờ, để dùng chung câu báo lỗi.

### `Functions.ALL`

```java 39
private static final Map<String, Definition> ALL = new HashMap<>();
```

- **Dòng 39.** Mẫu *Registry*.

### `Functions.static`

```java 41
static {
    // Đỉnh, cạnh, đường đi
    one(
            "id",
            element -> element instanceof Relationship relationship
                    ? relationship.id().toString()
                    : ((Node) element).id());
    one(
            "elementid",
            element -> element instanceof Relationship
                    ? CypherValues.text(element)
                    : CypherValues.text((Node) element));
    one("labels", node -> List.of(((Node) node).label()));
    one("type", link -> ((Relationship) link).label());
    one("startnode", link -> ((Relationship) link).source());
    one("endnode", link -> ((Relationship) link).target());
    // Hai hàm này nhận cả đỉnh và cạnh: Evaluator đã đổi chúng thành Map thuộc tính.
    one("properties", properties -> new LinkedHashMap<>((Map<?, ?>) properties));
    one("keys", properties -> List.copyOf(((Map<?, ?>) properties).keySet()));
    one(
            "nodes",
            path -> ((Path) path)
                    .steps().stream().filter(Node.class::isInstance).toList());
    one(
            "relationships",
            path -> ((Path) path)
                    .steps().stream().filter(Relationship.class::isInstance).toList());
    one("length", path -> (long) ((Path) path).steps().size() / 2);

    // Danh sách
    one("size", value -> (long) (value instanceof String text ? text.length() : ((List<?>) value).size()));
    one("isempty", value -> switch (value) {
        case String text -> text.isEmpty();
        case Map<?, ?> map -> map.isEmpty();
        default -> ((List<?>) value).isEmpty();
    });
    one("head", list -> ((List<?>) list).isEmpty() ? null : ((List<?>) list).getFirst());
    one("last", list -> ((List<?>) list).isEmpty() ? null : ((List<?>) list).getLast());
    one("tail", list -> ((List<?>) list).isEmpty() ? list : ((List<?>) list).subList(1, ((List<?>) list).size()));
    one(
            "reverse",
            value -> value instanceof String text
                    ? new StringBuilder(text).reverse().toString()
                    : ((List<?>) value).reversed());
    define("range", 2, 3, a -> range((Long) a.get(0), (Long) a.get(1), a.size() > 2 ? (Long) a.get(2) : 1));

    // Đổi kiểu
    one("tostring", CypherValues::text);
    one("tointeger", Functions::integer);
    one("tofloat", Functions::real);
    one(
            "toboolean",
            value -> value instanceof Boolean
                    ? value
                    : switch (((String) value).strip().toLowerCase(Locale.ROOT)) {
                        case "true" -> true;
                        case "false" -> false;
                        default -> null;
                    });

    // Chữ
    text("toupper", text -> text.toUpperCase(Locale.ROOT));
    text("upper", text -> text.toUpperCase(Locale.ROOT));
    text("tolower", text -> text.toLowerCase(Locale.ROOT));
    text("lower", text -> text.toLowerCase(Locale.ROOT));
    text("trim", String::strip);
    text("ltrim", String::stripLeading);
    text("rtrim", String::stripTrailing);
    define(
            "substring",
            2,
            3,
            a -> cut((String) a.get(0), (Long) a.get(1), a.size() > 2 ? (Long) a.get(2) : Long.MAX_VALUE));
    define("left", 2, 2, a -> cut((String) a.get(0), 0, (Long) a.get(1)));
    define("right", 2, 2, a -> {
        String text = (String) a.get(0);
        return cut(text, Math.max(0, text.length() - (Long) a.get(1)), Long.MAX_VALUE);
    });
    define("replace", 3, 3, a -> replace((String) a.get(0), (String) a.get(1), (String) a.get(2)));
    define("split", 2, 2, a -> List.of((Object[]) ((String) a.get(0)).split(Pattern.quote((String) a.get(1)), -1)));

    // Số
    one("abs", number -> number instanceof Long whole ? (Object) Math.absExact(whole) : Math.abs((Double) number));
    one("sign", number -> (long) Math.signum(((Number) number).doubleValue()));
    define("round", 1, 2, a -> {
        double scale = Math.pow(10, a.size() > 1 ? ((Long) a.get(1)).doubleValue() : 0);
        return Math.floor(((Number) a.get(0)).doubleValue() * scale + 0.5) / scale;
    });
    math("ceil", Math::ceil);
    math("floor", Math::floor);
    math("sqrt", Math::sqrt);
    math("exp", Math::exp);
    math("log", Math::log);
    math("log10", Math::log10);
    math("sin", Math::sin);
    math("cos", Math::cos);
    math("tan", Math::tan);
    math("asin", Math::asin);
    math("acos", Math::acos);
    math("atan", Math::atan);
    define("atan2", 2, 2, a -> Math.atan2(((Number) a.get(0)).doubleValue(), ((Number) a.get(1)).doubleValue()));
    define("pi", 0, 0, a -> Math.PI);
    define("e", 0, 0, a -> Math.E);
    define("rand", 0, 0, a -> ThreadLocalRandom.current().nextDouble());
    define("randomuuid", 0, 0, a -> UUID.randomUUID().toString());

    // Ngày giờ. Không có đối số thì là lúc bắt đầu chạy câu.
    define("date", 0, 1, a -> time(a.getFirst()).toLocalDate().atStartOfDay());
    define("datetime", 0, 1, a -> time(a.getFirst()));
    define("localdatetime", 0, 1, a -> time(a.getFirst()));
    define(
            "timestamp",
            0,
            0,
            a -> time(a.getFirst())
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli());
}
```

- **Dòng 43.** `one(`: `one` là hàm nhận đúng một giá trị. Khối `static { … }` chạy một lần khi lớp được nạp.
- **Dòng 51.** [`CypherValues.text`](#cyphervaluestext): Dạng chữ của một giá trị.
- **Dòng 59.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 63.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `isInstance` của `Class`: đối tượng có thuộc kiểu này không.
- **Dòng 84.** `reversed` của `List`: nhìn danh sách theo chiều ngược lại.
- **Dòng 95.** `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 131.** `sqrt` của `Math`: căn bậc hai.
- **Dòng 145.** `randomUUID` của `UUID`: mã ngẫu nhiên gần như không thể trùng.
- **Dòng 148.** `date()` không có đối số thì [`Functions.call`](#functionscall) đã nhét sẵn giờ bắt đầu câu vào `a`.
- **Dòng 158.** `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.

### `Functions.Functions`

```java 161
private Functions() {}
```

## `CypherValues.java`

*Lớp, 241 dòng, `query/cypher/value/CypherValues.java`.*

Quy tắc của Cypher về giá trị. Trong câu chỉ có: null, Boolean, Long, Double, String, LocalDateTime, UUID, byte[], List, Map, `Node`, `Relationship` và `Path`. Phép so sánh có null thì kết quả cũng là null, tức là "không biết".

Luật về giá trị của Cypher. Hai điều khác Java, người mới hay vấp:

- `null = null` ra **null** chứ không ra đúng. Null nghĩa là "không biết", hai thứ không biết thì không biết có bằng nhau không.
- `1 = 1.0` là **đúng**, trong khi Java coi `Long` và `Double` là khác.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối), `BigInteger` (số nguyên lớn tùy ý).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashMap` (bảng tra nhanh, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `UUID` (mã ngẫu nhiên không trùng).

**Dùng của dự án:** [`Path`](hop-dong.md#pathjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 25
public final class CypherValues {
    /** Danh sách hoặc chuỗi dài nhất mà một câu được tạo ra. */
    public static final int LONGEST = 1_000_000;

    private CypherValues() {}
```

### `CypherValues.list`

Giá trị này phải là danh sách. Null thì coi như danh sách rỗng.

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.contains`](#evaluatorcontains), [`Evaluator.comprehend`](#evaluatorcomprehend), [`Evaluator.quantify`](#evaluatorquantify), [`StartFinder.wantedIds`](tim-mau.md#startfinderwantedids), [`StartFinder.search`](tim-mau.md#startfindersearch) và 2 chỗ khác.*

```java 32
public static List<?> list(Object value) {
    return switch (value) {
        case null -> List.of();
        case List<?> items -> items;
        default -> throw bad("Cần một danh sách, nhưng lại nhận được %s", describe(value));
    };
}
```

- **Dòng 36.** [`CypherValues.describe`](#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.

### `CypherValues.of`

Đổi giá trị đang lưu hoặc được gửi lên về kiểu của Cypher, vốn chỉ có một kiểu số nguyên và một kiểu số thực.

*Ai gọi: [`Evaluator.stored`](#evaluatorstored), [`Evaluator.properties`](#evaluatorproperties), [`ValueParser.parameter`](cu-phap.md#valueparserparameter).*

```java 41
public static Object of(Object stored) {
    return switch (stored) {
        case Integer _, Short _, Byte _ -> ((Number) stored).longValue();
        // Đổi qua chữ, nếu không 1.1 sẽ thành 1.100000023841858.
        case Float number -> Double.valueOf(number.toString());
        case BigInteger number -> throw bad("Số %s quá lớn", number);
        case List<?> items -> items.stream().map(CypherValues::of).toList();
        case Map<?, ?> entries -> {
            Map<Object, Object> changed = new LinkedHashMap<>();
            entries.forEach((key, value) -> changed.put(key, of(value)));
            yield changed;
        }
        case null, default -> stored;
    };
}
```

- **Dòng 45.** `case Float number -> Double.valueOf(number.toString());`: `(double) 1.1f` ra 1.10000002384. Đi qua chữ thì ra 1.1 như người dùng nhìn thấy.

### `CypherValues.equal`

*Ai gọi: [`Evaluator.binary`](#evaluatorbinary), [`Evaluator.contains`](#evaluatorcontains), [`Evaluator.choose`](#evaluatorchoose), [`EdgeWalker.matches`](tim-mau.md#edgewalkermatches).*

```java 57
public static Boolean equal(Object a, Object b) {
    if (a == null || b == null) {
        return null;
    }
    if (a instanceof Number x && b instanceof Number y) {
        return compareNumbers(x, y) == 0;
    }
    if (a instanceof LocalDateTime || b instanceof LocalDateTime) {
        return date(a) != null && Objects.equals(date(a), date(b));
    }
    if (a instanceof UUID || b instanceof UUID) {
        return a.toString().equalsIgnoreCase(b.toString());
    }
    if (a instanceof List<?> x && b instanceof List<?> y) {
        if (x.size() != y.size()) {
            return false;
        }
        Boolean all = true;
        Iterator<?> other = y.iterator();
        for (Object item : x) {
            Boolean same = equal(item, other.next());
            if (Boolean.FALSE.equals(same)) {
                return false;
            }
            if (same == null) {
                all = null;
            }
        }
        return all;
    }
    if (a instanceof Map<?, ?> x && b instanceof Map<?, ?> y) {
        if (!x.keySet().equals(y.keySet())) {
            return false;
        }
        Boolean all = true;
        for (Map.Entry<?, ?> entry : x.entrySet()) {
            Boolean same = equal(entry.getValue(), y.get(entry.getKey()));
            if (Boolean.FALSE.equals(same)) {
                return false;
            }
            if (same == null) {
                all = null;
            }
        }
        return all;
    }
    return Objects.deepEquals(a, b);
}
```

- **Dòng 65.** [`CypherValues.date`](#cyphervaluesdate): Ngày giờ viết dưới dạng chữ cũng so được với thuộc tính ngày giờ.
- **Dòng 68.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.
- **Dòng 81.** `if (same == null) {`: `[1, null] = [1, 2]`: chưa thấy khác, nhưng có chỗ không biết, nên cả câu trả lời là không biết.
- **Dòng 92.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị.

### `CypherValues.compare`

Âm, 0 hay dương như thường lệ, hoặc null nếu hai giá trị này không so lớn nhỏ được với nhau.

*Ai gọi: [`Evaluator.compared`](#evaluatorcompared), [`CypherValues.order`](#cyphervaluesorder).*

```java 107
public static Integer compare(Object a, Object b) {
    if (a instanceof Number x && b instanceof Number y) {
        return Double.isNaN(x.doubleValue()) || Double.isNaN(y.doubleValue()) ? null : compareNumbers(x, y);
    }
    if (a instanceof String x && b instanceof String y) {
        return x.compareTo(y);
    }
    if (a instanceof Boolean x && b instanceof Boolean y) {
        return x.compareTo(y);
    }
    if (a instanceof LocalDateTime || b instanceof LocalDateTime) {
        LocalDateTime x = date(a);
        LocalDateTime y = date(b);
        return x == null || y == null ? null : x.compareTo(y);
    }
    return null;
}
```

- **Dòng 109.** `NaN` ("không phải số") không lớn hơn cũng không nhỏ hơn số nào.

### `CypherValues.order`

*Ai gọi: [`CypherValues`](#cyphervaluesjava).*

```java 128
private static int order(Object a, Object b) {
    int kinds = Integer.compare(kind(a), kind(b));
    if (kinds != 0) {
        return kinds;
    }
    if (a instanceof Number x && b instanceof Number y) {
        return compareNumbers(x, y);
    }
    if (a instanceof List<?> x && b instanceof List<?> y) {
        Iterator<?> other = y.iterator();
        for (Object item : x) {
            if (!other.hasNext()) {
                return 1;
            }
            int one = order(item, other.next());
            if (one != 0) {
                return one;
            }
        }
        return other.hasNext() ? -1 : 0;
    }
    Integer simple = compare(a, b);
    return simple != null ? simple : text(a).compareTo(text(b));
}
```

- **Dòng 129.** `int kinds = Integer.compare(kind(a), kind(b));`: `ORDER BY` phải xếp được cả cột lẫn lộn chữ và số. Xếp theo loại trước, cùng loại mới so giá trị.
- **Dòng 149.** [`CypherValues.compare`](#cyphervaluescompare): Âm, 0 hay dương như thường lệ, hoặc null nếu hai giá trị này không so lớn nhỏ được với nhau.
- **Dòng 150.** [`CypherValues.text`](#cyphervaluestext): Dạng chữ của một giá trị.

### `CypherValues.kind`

Khi sắp xếp những giá trị **khác loại** với nhau, số này quyết định loại nào đứng trước. Thứ tự lấy theo openCypher.

*Ai gọi: [`CypherValues.order`](#cyphervaluesorder).*

```java 153
private static int kind(Object value) {
    return switch (value) {
        case Map<?, ?> _ -> 0;
        case Node _ -> 1;
        case Relationship _ -> 2;
        case List<?> _ -> 3;
        case Path _ -> 4;
        case LocalDateTime _ -> 5;
        case String _, UUID _ -> 6;
        case Boolean _ -> 7;
        case Number _ -> 8;
        case null -> 10;
        default -> 9;
    };
}
```

- **Dòng 155.** `case Map<?, ?> _ -> 0;`: Dấu `_` là "tôi không cần tên cho giá trị này".
- **Dòng 164.** `case null -> 10;`: `null` luôn đứng cuối khi xếp tăng dần.

### `CypherValues.key`

Đổi giá trị thành khóa dùng được trong HashMap, sao cho hai giá trị coi là một thì khóa bằng nhau, ví dụ 1 và 1.0.

Để gộp nhóm và bỏ trùng bằng `HashMap`, hai giá trị "bằng nhau" theo Cypher phải thành hai khóa bằng nhau theo Java.

*Ai gọi: [`AggregateTotal.add`](chay.md#aggregatetotaladd), [`Aggregation.row`](chay.md#aggregationrow), [`Row.key`](#rowkey).*

```java 173
public static Object key(Object value) {
    return switch (value) {
        case Double number when number == Math.rint(number) && Math.abs(number) < 1L << 53 -> number.longValue();
        case byte[] bytes -> List.of("bytes", Values.show(bytes));
        case List<?> items -> items.stream().map(CypherValues::key).toList();
        case Map<?, ?> map -> {
            Map<Object, Object> keys = new HashMap<>();
            map.forEach((name, item) -> keys.put(name, key(item)));
            yield keys;
        }
        case null, default -> value;
    };
}
```

- **Dòng 175.** `1.0` thành `1`. Trên 2 mũ 53 thì `double` không còn giữ đúng từng số nguyên nên thôi. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.
- **Dòng 176.** `case byte[] bytes -> List.of("bytes", Values.show(bytes));`: Mảng trong Java so theo địa chỉ, không so nội dung. Phải đổi sang thứ so được.

### `CypherValues.compareNumbers`

*Ai gọi: [`CypherValues.equal`](#cyphervaluesequal), [`CypherValues.compare`](#cyphervaluescompare), [`CypherValues.order`](#cyphervaluesorder).*

```java 187
private static int compareNumbers(Number a, Number b) {
    if (a instanceof Long x && b instanceof Long y) {
        return x.compareTo(y);
    }
    double x = a.doubleValue();
    double y = b.doubleValue();
    if (!Double.isFinite(x) || !Double.isFinite(y)) {
        return Double.compare(x, y);
    }
    // So chính xác, vì số nguyên lớn đổi sang double sẽ bị làm tròn.
    return new BigDecimal(a.toString()).compareTo(new BigDecimal(b.toString()));
}
```

- **Dòng 197.** Chỉ dùng khi một bên là số thực. Hai số nguyên đã được so ở trên cho nhanh.

### `CypherValues.date`

Ngày giờ viết dưới dạng chữ cũng so được với thuộc tính ngày giờ.

*Ai gọi: [`Functions.time`](#functionstime), [`CypherValues.equal`](#cyphervaluesequal), [`CypherValues.compare`](#cyphervaluescompare).*

```java 201
public static LocalDateTime date(Object value) {
    return switch (value) {
        case LocalDateTime time -> time;
        case String text -> (LocalDateTime) Values.parse("ngày giờ", DataType.DATE, text);
        case null, default -> null;
    };
}
```

- **Dòng 204.** [`Values.parse`](../schema/kieu.md#valuesparse-2): Giá trị đúng kiểu `type`.

### `CypherValues.text`

Dạng chữ của một giá trị.

*Ai gọi: [`Evaluator.calculate`](#evaluatorcalculate), [`Functions`](#functionsjava), [`WriteClauses.removeVertex`](chay.md#writeclausesremovevertex), [`CypherValues.order`](#cyphervaluesorder), [`CypherValues.describe`](#cyphervaluesdescribe).*

```java 210
public static String text(Object value) {
    return switch (value) {
        case Node node -> String.valueOf(Values.show(node.id()));
        case Relationship relationship -> relationship.id().toString();
        case Path path ->
            path.steps().stream().map(CypherValues::text).toList().toString();
        case null, default -> String.valueOf(Values.show(value));
    };
}
```

### `CypherValues.describe`

Mô tả ngắn một giá trị, để viết câu báo lỗi.

Viết một giá trị cho câu báo lỗi: "Không đổi dấu được 'abc'".

*Ai gọi: [`Evaluator.property`](#evaluatorproperty), [`Evaluator.item`](#evaluatoritem), [`Evaluator.slice`](#evaluatorslice), [`Evaluator.hasLabel`](#evaluatorhaslabel), [`Evaluator.properties`](#evaluatorproperties), [`Evaluator.unary`](#evaluatorunary) và 10 chỗ khác.*

```java 221
public static String describe(Object value) {
    String kind = switch (value) {
        case null -> "null";
        case Node _ -> "đỉnh";
        case Relationship _ -> "cạnh";
        case Path _ -> "đường đi";
        case List<?> _ -> "danh sách";
        case Map<?, ?> _ -> "Map";
        case String text -> "'" + (text.length() > 40 ? text.substring(0, 40) + "…" : text) + "'";
        default -> text(value);
    };
    return kind;
}
```

- **Dòng 229.** `text.length() > 40 ? text.substring(0, 40) + "…"`: Chuỗi dài thì cắt, để câu báo lỗi không dài cả trang.

### `CypherValues.truth`

*Ai gọi: [`Evaluator.test`](#evaluatortest), [`Evaluator.unary`](#evaluatorunary), [`Evaluator.binary`](#evaluatorbinary), [`Evaluator.quantify`](#evaluatorquantify).*

```java 235
public static Boolean truth(Object value) {
    if (value == null || value instanceof Boolean) {
        return (Boolean) value;
    }
    throw bad("Chỗ này cần đúng hoặc sai, nhưng lại nhận được %s", describe(value));
}
```

### `CypherValues.ORDER`

```java 126
public static final Comparator<Object> ORDER = CypherValues::order;
```

## `ExactSum.java`

*Lớp, 132 dòng, `query/cypher/value/ExactSum.java`.*

Tổng của nhiều số mà không có sai số cộng dồn: cộng theo thứ tự nào, chia ra cho mấy luồng rồi ghép lại, cũng được đúng một kết quả. Tổng của số nguyên là đúng tuyệt đối. Tổng của số thực là số double gần tổng thật nhất, tính theo thuật toán của Shewchuk (như `math.fsum` của Python).

Cộng một triệu số thực theo cách thường thì sai số dồn lại, và **đổi thứ tự cộng là đổi kết quả**. Khi nhiều luồng cùng cộng thì thứ tự không cố định, nên cùng một câu có thể ra hai số khác nhau. Lớp này làm cho kết quả luôn giống nhau.

Ý tưởng: khi `x + y` bị làm tròn, tính được đúng phần bị mất. Giữ phần đó lại thành một số riêng thay vì bỏ đi.

**Mượn từ thư viện**

- Số chính xác: `BigInteger` (số nguyên lớn tùy ý).
- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép).

### Khai báo

```java 13
public final class ExactSum {
    private static final int HALF = Integer.SIZE;

    private long whole;
    /** Phần đã tràn ra khỏi {@link #whole}. */
    private BigInteger large = BigInteger.ZERO;

    private boolean real;
    /** Những số không chồng lên nhau, nhỏ đứng trước; tổng của chúng đúng bằng tổng các số thực đã cộng. */
    private double[] parts = {};

    private int size;
    /** Vô cực hoặc NaN, khi đã có số như vậy. */
    private double broken;
```

### `ExactSum.add`

*Ai gọi: [`AggregateTotal.add`](chay.md#aggregatetotaladd). Kiểm thử gọi thẳng: `ExactSumTest`.*

```java 28
public void add(Number number) {
    if (number instanceof Long exact) {
        addWhole(exact);
    } else {
        real = true;
        addReal(number.doubleValue());
    }
}
```

### `ExactSum.add (2)`

*Ai gọi: [`AggregateTotal.merge`](chay.md#aggregatetotalmerge). Kiểm thử gọi thẳng: `ExactSumTest`.*

```java 37
public void add(ExactSum other) {
    addWhole(other.whole);
    large = large.add(other.large);
    real |= other.real;
    broken += other.broken;
    for (int i = 0; i < other.size; i++) {
        addReal(other.parts[i]);
    }
}
```

### `ExactSum.addWhole`

*Ai gọi: [`ExactSum.add`](#exactsumadd), [`ExactSum.add`](#exactsumadd-2).*

```java 47
private void addWhole(long number) {
    long sum = whole + number;
    if (((whole ^ sum) & (number ^ sum)) < 0) {
        large = large.add(BigInteger.valueOf(whole));
        sum = number;
    }
    whole = sum;
}
```

- **Dòng 49.** `if (((whole ^ sum) & (number ^ sum)) < 0) {`: Mẹo nhận ra tràn số: hai số cùng dấu mà tổng khác dấu. Phần cũ được chuyển sang `BigInteger`, vốn không có giới hạn.

### `ExactSum.addReal`

*Ai gọi: [`ExactSum.add`](#exactsumadd), [`ExactSum.add`](#exactsumadd-2), [`ExactSum.doubleValue`](#exactsumdoublevalue).*

```java 56
private void addReal(double number) {
    double x = number;
    int kept = 0;
    for (int i = 0; i < size; i++) {
        double y = parts[i];
        double sum = x + y;
        double lost = Math.abs(x) < Math.abs(y) ? x - (sum - y) : y - (sum - x);
        if (lost != 0) {
            parts[kept++] = lost;
        }
        x = sum;
    }
    if (!Double.isFinite(x)) {
        broken += x;
        size = 0;
        return;
    }
    if (kept == parts.length) {
        parts = Arrays.copyOf(parts, Math.max(4, 2 * kept));
    }
    parts[kept] = x;
    size = kept + 1;
}
```

- **Dòng 62.** Đúng phần bị làm tròn mất. Bí quyết của cả thuật toán.
- **Dòng 74.** `copyOf` của `Arrays`: chép mảng sang mảng mới có cỡ khác.

### `ExactSum.result`

Chỉ cộng số nguyên thì ra số nguyên, có một số thực là ra số thực.

*Ai gọi: [`AggregateTotal.result`](chay.md#aggregatetotalresult). Kiểm thử gọi thẳng: `ExactSumTest`.*

```java 81
public Number result() {
    if (real) {
        return doubleValue();
    }
    BigInteger total = large.add(BigInteger.valueOf(whole));
    if (total.bitLength() >= Long.SIZE) {
        throw bad("Kết quả vượt quá khoảng của số nguyên");
    }
    return total.longValue();
}
```

- **Dòng 86.** `if (total.bitLength() >= Long.SIZE) {`: Giữa chừng tràn không sao, miễn kết quả cuối vừa.

### `ExactSum.doubleValue`

*Ai gọi: [`AggregateTotal.result`](chay.md#aggregatetotalresult), [`ExactSum.result`](#exactsumresult). Kiểm thử gọi thẳng: `ExactSumTest`.*

```java 92
public double doubleValue() {
    if (broken != 0) {
        return broken;
    }
    ExactSum all = new ExactSum();
    for (int i = 0; i < size; i++) {
        all.addReal(parts[i]);
    }
    BigInteger total = large.add(BigInteger.valueOf(whole));
    if (total.bitLength() < Long.SIZE) {
        // Hai nửa của một số long đều đổi sang double mà không bị làm tròn.
        all.addReal((double) (total.longValue() >> HALF << HALF));
        all.addReal((double) (total.longValue() & 0xFFFFFFFFL));
    } else {
        all.addReal(total.doubleValue());
    }
    return all.broken != 0 ? all.broken : all.rounded();
}
```

- **Dòng 103.** `all.addReal((double) (total.longValue() >> HALF << HALF));`: `double` chỉ giữ đúng 53 bit. Cắt số 64 bit thành hai nửa 32 bit thì nửa nào cũng giữ đúng.
- **Dòng 108.** [`ExactSum.rounded`](#exactsumrounded): Cộng từ số lớn xuống, dừng ở chỗ bắt đầu phải làm tròn.

### `ExactSum.rounded`

Cộng từ số lớn xuống, dừng ở chỗ bắt đầu phải làm tròn.

`parts` giữ tổng đúng tuyệt đối, chia thành nhiều số không chồng lên nhau, từ nhỏ tới lớn. Hàm này cộng chúng lại thành **một** số `double` gần nhất. Đây là thuật toán của Shewchuk, cùng cách với `math.fsum` của Python.

*Ai gọi: [`ExactSum.doubleValue`](#exactsumdoublevalue).*

```java 112
private double rounded() {
    int rest = size - 1;
    double sum = parts[rest];
    double lost = 0;
    while (rest > 0 && lost == 0) {
        double before = sum;
        double next = parts[--rest];
        sum = before + next;
        lost = next - (sum - before);
    }
    // Phần bỏ đi nằm đúng giữa hai số double thì những số nhỏ hơn nữa quyết định làm tròn về bên nào.
    if (rest > 0 && lost != 0 && Math.signum(lost) == Math.signum(parts[rest - 1])) {
        double twice = 2 * lost;
        double other = sum + twice;
        if (other - sum == twice) {
            sum = other;
        }
    }
    return sum;
}
```

- **Dòng 113.** `int rest = size - 1;`: Bắt đầu từ phần lớn nhất.
- **Dòng 120.** `lost = next - (sum - before);`: Phần bị rơi mất khi cộng. Bằng 0 nghĩa là cộng đúng hoàn toàn, đi tiếp.
- **Dòng 123.** `Math.signum(lost) == Math.signum(parts[rest - 1])`: Phần rơi mất và phần nhỏ tiếp theo cùng dấu thì có thể phải làm tròn sang phía bên kia.
- **Dòng 126.** `if (other - sum == twice) {`: Chỉ sửa khi phần rơi mất đúng bằng một nửa bước.

## `Node.java`

*Lớp, 67 dòng, `query/cypher/value/Node.java`.*

Đỉnh trong lúc chạy câu. Đi qua cạnh thì mới biết ID và loại; thuộc tính chỉ được đọc khi có chỗ cần tới.

Bọc [`Vertex`](../graphdata/kieu.md#vertexjava), và có thể **chưa đọc** nội dung. `MATCH (a)-->(b) RETURN count(b)` đi qua một triệu đỉnh `b` mà không mở đỉnh nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 10
public final class Node {
    private final Object id;
    private final String label;
    private Vertex loaded;
```

- **Dòng 13.** `loaded`: [`Vertex`](../graphdata/kieu.md#vertexjava).

### `Node (tạo)`

*Ai gọi: [`StartFinder.bind`](tim-mau.md#startfinderbind), [`WriteClauses.addVertex`](chay.md#writeclausesaddvertex).*

```java 15
public Node(Vertex vertex) {
    this(vertex.id(), vertex.label());
    this.loaded = vertex;
}
```

### `Node.require`

Giá trị này phải là một đỉnh, không thì câu viết sai.

*Ai gọi: [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`EdgeWalker.tryEdges`](tim-mau.md#edgewalkertryedges), [`EdgeWalker.endOf`](tim-mau.md#edgewalkerendof), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath), [`SearchSplitter.nextOfEdge`](tim-mau.md#searchsplitternextofedge), [`ShortestPathFinder.find`](tim-mau.md#shortestpathfinderfind) và 1 chỗ khác.*

```java 26
public static Node require(Object value) {
    if (value instanceof Node node) {
        return node;
    }
    throw bad("Chỗ này cần một đỉnh, nhưng lại nhận được %s", CypherValues.describe(value));
}
```

- **Dòng 30.** [`CypherValues.describe`](#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.

### `Node.id`

*Ai gọi: [`Evaluator.property`](#evaluatorproperty), [`Functions`](#functionsjava), [`EdgeWalker.edgesFrom`](tim-mau.md#edgewalkeredgesfrom-2), [`SearchSplitter.splitRemaining`](tim-mau.md#searchsplittersplitremaining), [`ShortestPathFinder.find`](tim-mau.md#shortestpathfinderfind), [`WriteClauses.addEdge`](chay.md#writeclausesaddedge) và 6 chỗ khác.*

```java 33
public Object id() {
    return id;
}
```

### `Node.label`

*Ai gọi: [`Evaluator.hasLabel`](#evaluatorhaslabel), [`Functions`](#functionsjava).*

```java 37
public String label() {
    return label;
}
```

### `Node.loaded`

Nội dung đã đọc, null là chưa đọc.

*Ai gọi: [`QueryMemory.size`](#querymemorysize-2).*

```java 42
public Vertex loaded() {
    return loaded;
}
```

### `Node.read`

Nhiều luồng có thể cùng hỏi một đỉnh. Cùng lắm là đọc hai lần, vì `Vertex` không sửa được.

*Ai gọi: [`Evaluator.property`](#evaluatorproperty), [`Evaluator.properties`](#evaluatorproperties), [`Evaluator.elementOf`](#evaluatorelementof), [`Evaluator.plain`](#evaluatorplain).*

```java 47
public Vertex read(LimitedGraphSession data) {
    Vertex now = loaded;
    if (now == null) {
        Vertex found = data.vertex(id);
        now = found != null ? found : new Vertex(id, label, Map.of());
    }
    now = data.current(now);
    loaded = now;
    return now;
}
```

- **Dòng 51.** `new Vertex(id, label, Map.of())`: Cạnh vẫn còn mà đỉnh vừa hết hạn hoặc bị xóa. Coi như đỉnh không có thuộc tính. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 53.** `now = data.current(now);`: Trong câu có ghi, đỉnh có thể vừa bị sửa. Lấy bản mới nhất.

### `Node.equals`

*Ai gọi: [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`EdgeWalker.otherEnd`](tim-mau.md#edgewalkerotherend), [`EdgeWalker.reach`](tim-mau.md#edgewalkerreach), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath), [`ShortestPathFinder.find`](tim-mau.md#shortestpathfinderfind), [`StartFinder.bindEnds`](tim-mau.md#startfinderbindends) và 1 chỗ khác.*

```java 58
@Override
public boolean equals(Object other) {
    return other instanceof Node node && node.id.equals(id);
}
```

- **Dòng 58.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 60.** `node.id.equals(id)`: Hai `Node` cùng ID là một đỉnh, dù một cái đã đọc một cái chưa.

### `Node.hashCode`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 63
@Override
public int hashCode() {
    return id.hashCode();
}
```

### `Node.Node`

```java 20
public Node(Object id, String label) {
    this.id = id;
    this.label = label;
}
```

## `QueryMemory.java`

*Lớp, 154 dòng, `query/cypher/value/QueryMemory.java`.*

Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ. Đơn vị là một dòng, chừng 100 byte. Có hai phần: những gì một bước phải giữ lại (`keep`), ví dụ để sắp xếp; và những danh sách, chữ dài vừa tạo ra (`made`), được bỏ đi khi làm xong dòng đang đứng.

Đếm xem một câu đang chiếm bao nhiêu bộ nhớ. Không có lớp này thì một câu `ORDER BY` trên bảng lớn làm hết bộ nhớ, và **mọi người dùng** cùng bị đứng.

Không đo bằng byte thật, vì Java không cho biết. Đếm theo "một dòng cỡ 100 byte" là đủ để dừng đúng lúc.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).

**Dùng của dự án:** [`Path`](hop-dong.md#pathjava).

### Khai báo

```java 15
public final class QueryMemory {
    /** Tám câu cùng chạy hết phần thì chiếm chừng một nửa bộ nhớ. Máy chủ ít bộ nhớ thì phần của mỗi câu nhỏ đi. */
    private static final long MOST = Math.clamp(Runtime.getRuntime().maxMemory() / 2048, 100_000, 1_000_000);
    /** Nhiều luồng cùng ghi vào một chỗ thì chậm, nên mỗi luồng gom chừng này rồi mới báo một lần. */
    private static final int TOGETHER = 256;

    private static final int TEXT = 64;
    private static final int ITEMS = 4;
    private static final int ENTRIES = 2;

    private final AtomicLong all;
    private long reported;
    private long waiting;
    /** Phần của những giá trị vừa tạo ra, đã nằm trong {@code reported} và {@code waiting}. */
    private long made;
```

- **Dòng 17.** Máy có 2 GB cho Java thì mỗi câu được khoảng một triệu dòng. `maxMemory` của `Runtime`: bộ nhớ tối đa Java được dùng.
- **Dòng 19.** `private static final int TOGETHER = 256;`: Gom rồi mới báo vào chỗ đếm chung, vì `AtomicLong` mà nhiều luồng tranh nhau ghi thì chậm.
- **Dòng 25.** `all`: số đếm lớn nhiều luồng tăng an toàn.

### `QueryMemory (tạo)`

Cho luồng chính.

*Ai gọi: [`Evaluator`](#evaluator-tạo).*

```java 32
public QueryMemory() {
    this(new AtomicLong());
}
```

### `QueryMemory.keep`

*Ai gọi: [`Evaluator.plain`](#evaluatorplain), [`QueryMemory.drop`](#querymemorydrop), [`QueryMemory.hold`](#querymemoryhold), [`RetainedMemory.keep`](#retainedmemorykeep).*

```java 41
public void keep(long rows) {
    waiting += rows;
    if (Math.abs(waiting) >= TOGETHER) {
        report();
    }
}
```

### `QueryMemory.drop`

*Ai gọi: [`RetainedMemory.clear`](#retainedmemoryclear).*

```java 48
public void drop(long rows) {
    keep(-rows);
}
```

### `QueryMemory.made`

Tính giá trị vừa tạo vào phần đang chiếm. Những gì nằm bên trong nó đã được tính lúc chúng được tạo.

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.comprehend`](#evaluatorcomprehend).*

```java 55
public Object made(Object value) {
    long rows = switch (value) {
        case String text -> text.length() / TEXT;
        case Collection<?> items -> items.size() / ITEMS;
        case Map<?, ?> map -> map.size() / ENTRIES;
        case null, default -> 0;
    };
    if (rows > 0) {
        hold(rows);
    }
    return value;
}
```

- **Dòng 62.** `if (rows > 0) {`: Giá trị nhỏ thì không tính, để câu thường không bị chậm.

### `QueryMemory.mark`

Đánh dấu lúc này, để sau đó `back` bỏ hết những gì được tạo ra từ đây.

Dùng theo cặp với `back`, giống đặt dấu trang rồi quay lại: làm xong một dòng thì mọi thứ tạm của dòng đó coi như đã bỏ.

*Ai gọi: [`Evaluator.test`](#evaluatortest), [`Evaluator.value`](#evaluatorvalue), [`Evaluator.comprehend`](#evaluatorcomprehend), [`Evaluator.quantify`](#evaluatorquantify), [`Aggregation.row`](chay.md#aggregationrow), [`EachRow.row`](chay.md#eachrowrow) và 1 chỗ khác.*

```java 69
public long mark() {
    return made;
}
```

### `QueryMemory.back`

*Ai gọi: [`Evaluator.test`](#evaluatortest), [`Evaluator.quantify`](#evaluatorquantify), [`Aggregation.row`](chay.md#aggregationrow), [`EachRow.row`](chay.md#eachrowrow), [`Sorting.row`](chay.md#sortingrow), [`QueryMemory.back`](#querymemoryback-2).*

```java 73
public void back(long mark) {
    if (made != mark) {
        hold(mark - made);
    }
}
```

### `QueryMemory.back (2)`

Bỏ hết những gì được tạo ra từ lúc đánh dấu, trừ kết quả này.

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.comprehend`](#evaluatorcomprehend).*

```java 80
public Object back(long mark, Object result) {
    back(mark);
    long rows = size(result);
    if (rows > 0) {
        hold(rows);
    }
    return result;
}
```

- **Dòng 82.** [`QueryMemory.size`](#querymemorysize): Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong.

### `QueryMemory.hold`

*Ai gọi: [`QueryMemory.made`](#querymemorymade), [`QueryMemory.back`](#querymemoryback), [`QueryMemory.back`](#querymemoryback-2).*

```java 89
private void hold(long rows) {
    made += rows;
    keep(rows);
}
```

### `QueryMemory.size`

Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong. Quá phần của một câu thì thôi không đếm tiếp.

*Ai gọi: [`Evaluator.plain`](#evaluatorplain), [`AggregateTotal.merge`](chay.md#aggregatetotalmerge), [`QueryMemory.back`](#querymemoryback-2), [`RetainedMemory.size`](#retainedmemorysize).*

```java 97
public static long size(Object value) {
    return size(value, MOST);
}
```

### `QueryMemory.size (2)`

*Ai gọi: [`QueryMemory.size`](#querymemorysize), [`QueryMemory.sum`](#querymemorysum).*

```java 101
private static long size(Object value, long most) {
    return switch (value) {
        case String text -> text.length() / TEXT;
        // Mỗi danh sách tính ít nhất là một, để danh sách lồng nhau nhiều lớp cũng mau chạm mức dừng.
        case Collection<?> items -> 1 + items.size() / ITEMS + sum(items, most);
        case Map<?, ?> map -> 1 + map.size() / ENTRIES + sum(map.values(), most);
        case Path path -> 1 + path.steps().size();
        case Node node -> node.loaded() == null ? 0 : size(node.loaded().properties(), most);
        case Relationship relationship -> size(relationship.loaded().properties(), most);
        case null, default -> 0;
    };
}
```

- **Dòng 108.** `case Node node -> node.loaded() == null ? 0`: Đỉnh chưa đọc nội dung thì gần như không tốn gì.

### `QueryMemory.sum`

*Ai gọi: [`QueryMemory.size`](#querymemorysize-2).*

```java 114
private static long sum(Collection<?> items, long most) {
    long sum = 0;
    for (Object item : items) {
        sum += size(item, most - sum);
        if (sum > most) {
            break;
        }
    }
    return sum;
}
```

### `QueryMemory.handOver`

Giao mọi thứ đang giữ cho luồng khác. Trả về số lượng, để bên nhận trừ khỏi chỗ đếm chung khi đã nhận.

*Ai gọi: [`ParallelSegment.Helper.handOver`](chay.md#parallelsegmenthelperhandover).*

```java 128
public long handOver() {
    report();
    long given = reported;
    reported = 0;
    return given;
}
```

### `QueryMemory.forget`

Bỏ mọi thứ đang giữ.

*Ai gọi: [`ParallelSegment.Helper.work`](chay.md#parallelsegmenthelperwork).*

```java 136
public void forget() {
    all.addAndGet(-reported);
    reported = 0;
    waiting = 0;
    made = 0;
}
```

### `QueryMemory.report`

*Ai gọi: [`QueryMemory.keep`](#querymemorykeep), [`QueryMemory.handOver`](#querymemoryhandover).*

```java 143
private void report() {
    reported += waiting;
    long total = all.addAndGet(waiting);
    waiting = 0;
    check(
            total <= MOST,
            "Câu này phải giữ quá nhiều dữ liệu trong bộ nhớ, hơn %d dòng (danh "
                    + "sách và chữ dài tính bằng nhiều dòng). "
                    + "Hãy thu hẹp điều kiện hoặc thêm LIMIT",
            MOST);
}
```

- **Dòng 147.** `check(`: Dừng câu ở đây, với lời khuyên cụ thể.

### `QueryMemory.QueryMemory`

```java 37
public QueryMemory(AtomicLong all) {
    this.all = all;
}
```

## `Relationship.java`

*Lớp, 60 dòng, `query/cypher/value/Relationship.java`.*

Cạnh trong lúc chạy câu.

Cạnh thì đi tới đâu đã đọc trọn tới đó, nên không có chuyện chưa đọc như [`Node`](#nodejava).

**Dùng của dự án:** [`LimitedGraphSession`](../execution/hop-dong.md#limitedgraphsessionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava).

### Khai báo

```java 10
public final class Relationship {
    private Edge loaded;

    public Relationship(Edge edge) {
        this.loaded = edge;
    }
```

- **Dòng 11.** `loaded`: [`Edge`](../graphdata/kieu.md#edgejava). Cạnh đi từ `id.source()` tới `id.target()`.

### `Relationship.require`

Giá trị này phải là một cạnh, không thì câu viết sai.

*Ai gọi: [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`SearchSplitter.edgeBetween`](tim-mau.md#searchsplitteredgebetween), [`StartFinder.findEdge`](tim-mau.md#startfinderfindedge).*

```java 18
public static Relationship require(Object value) {
    if (value instanceof Relationship relationship) {
        return relationship;
    }
    throw bad("Chỗ này cần một cạnh, nhưng lại nhận được %s", CypherValues.describe(value));
}
```

- **Dòng 22.** [`CypherValues.describe`](#cyphervaluesdescribe): Mô tả ngắn một giá trị, để viết câu báo lỗi.

### `Relationship.id`

*Ai gọi: [`Evaluator.property`](#evaluatorproperty), [`Functions`](#functionsjava), [`SearchSplitter.splitRemaining`](tim-mau.md#searchsplittersplitremaining), [`WriteClauses.hold`](chay.md#writeclauseshold), [`WriteClauses.update`](chay.md#writeclausesupdate), [`WriteClauses.delete`](chay.md#writeclausesdelete) và 3 chỗ khác.*

```java 25
public EdgeId id() {
    return loaded.id();
}
```

### `Relationship.label`

*Ai gọi: [`Evaluator.hasLabel`](#evaluatorhaslabel), [`Functions`](#functionsjava).*

```java 29
public String label() {
    return loaded.label();
}
```

### `Relationship.source`

*Ai gọi: [`Functions`](#functionsjava), [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`EdgeWalker.otherEnd`](tim-mau.md#edgewalkerotherend), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath), [`ShortestPathFinder.isUsable`](tim-mau.md#shortestpathfinderisusable), [`StartFinder.bindEnds`](tim-mau.md#startfinderbindends).*

```java 33
public Node source() {
    return new Node(loaded.source(), loaded.sourceLabel());
}
```

- **Dòng 34.** `return new Node(loaded.source(), loaded.sourceLabel());`: Tạo đỉnh "chưa đọc" từ những gì cạnh biết sẵn.

### `Relationship.target`

*Ai gọi: [`Functions`](#functionsjava), [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`EdgeWalker.otherEnd`](tim-mau.md#edgewalkerotherend), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath), [`ShortestPathFinder.isUsable`](tim-mau.md#shortestpathfinderisusable), [`StartFinder.bindEnds`](tim-mau.md#startfinderbindends).*

```java 37
public Node target() {
    return new Node(loaded.target(), loaded.targetLabel());
}
```

### `Relationship.loaded`

*Ai gọi: [`QueryMemory.size`](#querymemorysize-2).*

```java 41
public Edge loaded() {
    return loaded;
}
```

### `Relationship.read`

*Ai gọi: [`Evaluator.property`](#evaluatorproperty), [`Evaluator.properties`](#evaluatorproperties), [`Evaluator.elementOf`](#evaluatorelementof), [`Evaluator.plain`](#evaluatorplain).*

```java 45
public Edge read(LimitedGraphSession data) {
    Edge now = data.current(loaded);
    loaded = now;
    return now;
}
```

- **Dòng 46.** [`LimitedGraphSession.current`](../execution/hop-dong.md#limitedgraphsessioncurrent-2): Như `current()`, với cạnh.

### `Relationship.equals`

*Ai gọi: [`EdgeWalker.isUsed`](tim-mau.md#edgewalkerisused).*

```java 51
@Override
public boolean equals(Object other) {
    return other instanceof Relationship relationship && relationship.id().equals(id());
}
```

- **Dòng 51.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `Relationship.hashCode`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 56
@Override
public int hashCode() {
    return id().hashCode();
}
```

## `RetainedMemory.java`

*Lớp, 67 dòng, `query/cypher/value/RetainedMemory.java`.*

Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại. Cùng một danh sách dài nằm ở nhiều dòng thì chỉ tính một lần.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `IdentityHashMap` (bảng tra coi hai đối tượng là một chỉ khi đúng cùng một đối tượng), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).

### Khai báo

```java 12
public final class RetainedMemory {
    private static final int LONG = 64;
    private static final int COLUMNS = 4;

    private final QueryMemory queryMemory;
    private final Set<Object> counted = Collections.newSetFromMap(new IdentityHashMap<>());
    private long total;

    public RetainedMemory(QueryMemory queryMemory) {
        this.queryMemory = queryMemory;
    }
```

- **Dòng 16.** `queryMemory`: [`QueryMemory`](#querymemoryjava). Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ.
- **Dòng 17.** `Collections.newSetFromMap(new IdentityHashMap<>())`: So theo **cùng một đối tượng**, không so nội dung. Một danh sách nằm ở nghìn dòng vẫn chỉ chiếm một chỗ.

### `RetainedMemory.row`

Giữ thêm một dòng. Trả về độ nặng của nó, để `drop` khi bỏ riêng dòng đó.

*Ai gọi: [`Aggregation.row`](chay.md#aggregationrow), [`AllRows.row`](chay.md#allrowsrow), [`DistinctRows.row`](chay.md#distinctrowsrow), [`ResultSender.send`](chay.md#resultsendersend), [`Sorting.row`](chay.md#sortingrow), [`ParallelSegment.Helper.keep`](chay.md#parallelsegmenthelperkeep).*

```java 25
public long row(Row row) {
    long size = 1;
    int columns = 0;
    for (Row at = row; at.before() != null; at = at.before()) {
        columns++;
        size += size(at.value());
    }
    return keep(size + columns / COLUMNS);
}
```

- **Dòng 28.** `for (Row at = row; at.before() != null; at = at.before())`: Đi dọc móc xích, cộng độ nặng từng biến.

### `RetainedMemory.value`

Giữ thêm một giá trị.

*Ai gọi: [`AggregateTotal.addFrom`](chay.md#aggregatetotaladdfrom).*

```java 36
public long value(Object value) {
    return keep(1 + size(value));
}
```

### `RetainedMemory.keep`

*Ai gọi: [`Aggregation.merge`](chay.md#aggregationmerge), [`RetainedMemory.row`](#retainedmemoryrow), [`RetainedMemory.value`](#retainedmemoryvalue), [`RetainedMemory.drop`](#retainedmemorydrop).*

```java 40
public long keep(long size) {
    queryMemory.keep(size);
    total += size;
    return size;
}
```

### `RetainedMemory.drop`

*Ai gọi: [`Sorting.trim`](chay.md#sortingtrim).*

```java 46
public void drop(long size) {
    keep(-size);
}
```

### `RetainedMemory.clear`

Không giữ gì nữa.

*Ai gọi: [`Aggregation.end`](chay.md#aggregationend), [`AllRows.end`](chay.md#allrowsend), [`DistinctRows.clear`](chay.md#distinctrowsclear), [`ResultSender.clear`](chay.md#resultsenderclear), [`Sorting.end`](chay.md#sortingend).*

```java 51
public void clear() {
    queryMemory.drop(total);
    handOver();
}
```

- **Dòng 53.** [`RetainedMemory.handOver`](#retainedmemoryhandover): Những thứ đang giữ đã giao cho bên khác, họ tự tính tiếp.

### `RetainedMemory.handOver`

Những thứ đang giữ đã giao cho bên khác, họ tự tính tiếp.

Giao cho luồng khác thì mình thôi tính, nhưng không trừ khỏi chỗ đếm chung.

*Ai gọi: [`Aggregation.release`](chay.md#aggregationrelease), [`ParallelSegment.Helper.handOver`](chay.md#parallelsegmenthelperhandover), [`RetainedMemory.clear`](#retainedmemoryclear).*

```java 57
public void handOver() {
    total = 0;
    counted.clear();
}
```

### `RetainedMemory.size`

*Ai gọi: [`RetainedMemory.row`](#retainedmemoryrow), [`RetainedMemory.value`](#retainedmemoryvalue).*

```java 62
private long size(Object value) {
    return value instanceof List<?> items && items.size() >= LONG && !counted.add(value)
            ? 0
            : QueryMemory.size(value);
}
```

- **Dòng 65.** [`QueryMemory.size`](#querymemorysize): Giá trị này nặng bằng mấy dòng, tính cả mọi thứ bên trong.

## `Row.java`

*Record, 49 dòng, `query/cypher/value/Row.java`.*

Một dòng đang đi qua các mệnh đề: tên biến và giá trị. Thêm biến là nối thêm một mắt xích, không chép lại cả dòng.

Một dòng dữ liệu đang chạy qua câu. Là danh sách móc xích, mỗi mắt giữ một biến:

```text
c = Cúc  →  b = Bình  →  a = An  →  EMPTY
```

Thêm biến là tạo một mắt mới trỏ vào mắt cũ. Một triệu dòng cùng xuất phát từ `a = An` thì chung nhau mắt đó. Kỹ thuật này tên là *persistent data structure*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 8
public record Row(Row before, String name, Object value) {
    public static final Row EMPTY = new Row(null, null, null);
```

### `Row.with`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`Evaluator.comprehend`](#evaluatorcomprehend), [`Evaluator.quantify`](#evaluatorquantify), [`EdgeWalker.reach`](tim-mau.md#edgewalkerreach), [`PathBinder.bindPath`](tim-mau.md#pathbinderbindpath), [`ShortestPathFinder.passes`](tim-mau.md#shortestpathfinderpasses) và 15 chỗ khác.*

```java 11
public Row with(String name, Object value) {
    return new Row(this, name, value);
}
```

### `Row.has`

*Ai gọi: [`EdgeWalker.follow`](tim-mau.md#edgewalkerfollow), [`PatternMatcher.choosePlan`](tim-mau.md#patternmatcherchooseplan), [`SearchSplitter.isOnLastEdge`](tim-mau.md#searchsplitterisonlastedge), [`SearchSplitter.nextPlaces`](tim-mau.md#searchsplitternextplaces), [`WriteClauses.create`](chay.md#writeclausescreate).*

```java 15
public boolean has(String wanted) {
    return find(wanted) != null;
}
```

### `Row.get`

*Ai gọi: [`Evaluator.value`](#evaluatorvalue), [`EdgeWalker.checkKnownEdge`](tim-mau.md#edgewalkercheckknownedge), [`EdgeWalker.tryEdges`](tim-mau.md#edgewalkertryedges), [`EdgeWalker.endOf`](tim-mau.md#edgewalkerendof), [`EdgeWalker.reach`](tim-mau.md#edgewalkerreach), [`EdgeWalker.isUsed`](tim-mau.md#edgewalkerisused) và 10 chỗ khác.*

```java 19
public Object get(String wanted) {
    Row found = find(wanted);
    if (found == null) {
        throw new IllegalStateException("Dòng không có biến " + wanted);
    }
    return found.value;
}
```

- **Dòng 22.** [`SemanticChecker`](cu-phap.md#semanticcheckerjava) đã kiểm trước, nên tới đây mà thiếu là lỗi lập trình, không phải lỗi người dùng.

### `Row.only`

Chỉ giữ những biến này.

*Ai gọi: [`NestedQuery.row`](chay.md#nestedqueryrow), [`ProjectionBuilder.connect`](chay.md#projectionbuilderconnect).*

```java 28
public Row only(List<String> names) {
    Row only = EMPTY;
    for (String wanted : names) {
        only = only.with(wanted, get(wanted));
    }
    return only;
}
```

### `Row.key`

Khóa để biết hai dòng có cùng giá trị ở những biến này không.

*Ai gọi: [`DistinctRows.row`](chay.md#distinctrowsrow), [`ResultSender.send`](chay.md#resultsendersend).*

```java 37
public Object key(List<String> names) {
    return names.stream().map(wanted -> CypherValues.key(get(wanted))).toList();
}
```

- **Dòng 38.** [`CypherValues.key`](#cyphervalueskey): Đổi giá trị thành khóa dùng được trong HashMap, sao cho hai giá trị coi là một thì khóa bằng nhau, ví dụ 1 và 1.0.

### `Row.find`

*Ai gọi: [`Row.has`](#rowhas), [`Row.get`](#rowget).*

```java 41
private Row find(String wanted) {
    for (Row row = this; row.before != null; row = row.before) {
        if (row.name.equals(wanted)) {
            return row;
        }
    }
    return null;
}
```

- **Dòng 42.** `for (Row row = this; row.before != null; row = row.before)`: Tìm từ mắt mới nhất, nên biến gán sau che biến gán trước. Mỗi câu chỉ có vài biến nên đi tuần tự vẫn nhanh hơn `HashMap`.

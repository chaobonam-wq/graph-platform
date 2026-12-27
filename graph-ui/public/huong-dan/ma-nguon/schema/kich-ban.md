# Cấu trúc viết bằng câu lệnh

Thuộc module [`schema`](../schema.md).

Trang này có 6 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`SchemaScript.java`](#schemascriptjava) | Lớp | Đọc và viết câu lệnh schema kiểu HugeGraph, ví dụ `graph.schema().propertyKey('tên').asText().ifNotExist().create()`. |
| [`SchemaScriptParser.java`](#schemascriptparserjava) | Lớp | Đọc câu lệnh schema thành từng lệnh, mỗi lệnh là một chuỗi lời gọi nối nhau. |
| [`SchemaScriptWriter.java`](#schemascriptwriterjava) | Lớp | Viết cả schema thành câu lệnh. |
| [`ScriptCall.java`](#scriptcalljava) | Record | Một lần gọi trong câu lệnh schema, ví dụ `properties('tên', 'tuổi')`. |
| [`ScriptForms.java`](#scriptformsjava) | Lớp | Đổi các lời gọi của một lệnh `create()` thành mẫu khai báo, giống hệt mẫu mà giao diện gửi lên. |
| [`ScriptWords.java`](#scriptwordsjava) | Lớp | Mỗi giá trị trong schema ứng với từ nào trong câu lệnh, ví dụ `asText` là `DataType.TEXT`. |

## `SchemaScript.java`

*Lớp, 199 dòng, `schema/script/SchemaScript.java`.*

Đọc và viết câu lệnh schema kiểu HugeGraph, ví dụ `graph.schema().propertyKey('tên').asText().ifNotExist().create()`. Chỉ hiểu các lệnh khai báo bên dưới, không chạy mã nào khác.

Mỗi lệnh kết thúc bằng một trong bốn cách như HugeGraph: `create()` thêm mới, `append()` thêm thuộc tính hay thông tin vào thứ đang có, `eliminate()` bỏ bớt thông tin tự đặt, `remove()` xóa hẳn.

Một **trình thông dịch nhỏ**. Trông giống mã Groovy nhưng không chạy Groovy: chỉ nhận đúng các lệnh khai báo. Nếu chạy Groovy thật thì ai gửi được câu lệnh là chạy được mọi thứ trên máy chủ.

Đọc file theo ba chặng, giống mọi trình thông dịch:

1. `split`: cắt chữ thành các mảnh (*tokenizer*).
2. `statement`: ghép mảnh thành danh sách lời gọi (*parser*).
3. `apply`: làm theo từng lời gọi trên [`SchemaDraft`](luat.md#schemadraftjava).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`SchemaDraft`](luat.md#schemadraftjava), [`SchemaForms.ChangeForm`](luat.md#schemaformsjava), [`SchemaForms.ChangePropertyForm`](luat.md#schemaformsjava), [`SchemaForms.EdgeForm`](luat.md#schemaformsjava), [`SchemaForms.PropertyForm`](luat.md#schemaformsjava), [`SchemaForms.VertexForm`](luat.md#schemaformsjava), [`ScriptForms.IndexOnLabel`](#scriptformsjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 27
public final class SchemaScript {
    private static final String ENDINGS = "lệnh phải kết thúc bằng create(), append(), eliminate() hoặc remove()";

    private SchemaScript() {}
```

- **Dòng 28.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `SchemaScript.run`

Áp dụng từng lệnh vào bản nháp. Báo lỗi kèm số dòng.

*Ai gọi: [`SchemaService.run`](dich-vu.md#schemaservicerun), [`SchemaService.check`](dich-vu.md#schemaservicecheck), [`SchemaTemplateService.checked`](dich-vu.md#schematemplateservicechecked). Kiểm thử gọi thẳng: `SplitterTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 33
public static void run(String script, SchemaDraft draft) {
    for (List<ScriptCall> calls : SchemaScriptParser.parse(script)) {
        try {
            apply(calls, draft);
        } catch (DomainException e) {
            throw e.at("Dòng " + calls.getFirst().line());
        }
    }
}
```

- **Dòng 34.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 37.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 38.** `throw e.at("Dòng " + calls.getFirst().line());`: Luật ở [`SchemaDraft`](luat.md#schemadraftjava) không biết gì về dòng. Ở đây bắt lỗi, gắn thêm số dòng rồi ném tiếp, người viết kịch bản 200 dòng tìm ra ngay chỗ sai. `getFirst` của `List`: phần tử đầu.

### `SchemaScript.apply`

*Ai gọi: [`SchemaScript.run`](#schemascriptrun).*

```java 43
private static void apply(List<ScriptCall> calls, SchemaDraft draft) {
    ScriptCall head = calls.getFirst();
    String name = head.text();
    check(calls.size() > 1, ENDINGS);
    List<ScriptCall> options = calls.subList(1, calls.size() - 1);
    switch (calls.getLast().name()) {
        case "create" -> create(head, name, options, draft);
        case "append" -> append(head, name, options, draft);
        case "eliminate" -> eliminate(head, name, options, draft);
        case "remove" -> {
            if (!options.isEmpty()) {
                throw options.getFirst().unknown();
            }
            remove(head, name, draft);
        }
        default -> throw bad(ENDINGS);
    }
}
```

- **Dòng 45.** [`ScriptCall.text`](#scriptcalltext): Đối số duy nhất, là một chuỗi.
- **Dòng 46.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 47.** `subList` của `List`: một khúc của danh sách, chưa chép ra.
- **Dòng 48.** `getLast` của `List`: phần tử cuối. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 50.** [`SchemaScript.append`](#schemascriptappend): Thêm vào thứ đang có: thuộc tính, thông tin tự đặt, thời hạn, tên hiện trên hình.
- **Dòng 52.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 58.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `SchemaScript.create`

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply).*

```java 64
private static void create(ScriptCall head, String name, List<ScriptCall> calls, SchemaDraft draft) {
    boolean skipExisting = calls.stream().anyMatch(SchemaScript::saysSkipExisting);
    List<ScriptCall> options =
            calls.stream().filter(call -> !isAboutExisting(call)).toList();
    switch (head.name()) {
        case "propertyKey" -> {
            PropertyForm form = ScriptForms.propertyKey(name, options);
            if (!skipExisting || !draft.hasPropertyKey(name)) {
                draft.addPropertyKey(form);
            }
        }
        case "vertexLabel" -> {
            VertexForm form = ScriptForms.vertexLabel(name, options);
            if (!skipExisting || !draft.hasVertexLabel(name)) {
                draft.addVertexLabel(form);
            }
        }
        case "edgeLabel" -> {
            EdgeForm form = ScriptForms.edgeLabel(name, options);
            if (!skipExisting || !draft.hasEdgeLabel(name)) {
                draft.addEdgeLabel(form);
            }
        }
        case "indexLabel" -> {
            IndexOnLabel index = ScriptForms.indexLabel(name, options);
            if (!skipExisting || !draft.hasIndex(name)) {
                draft.addIndex(index.vertexLabel(), index.edgeLabel(), index.form());
            }
        }
        default -> throw head.unknown();
    }
}
```

- **Dòng 65.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`SchemaScript.saysSkipExisting`](#schemascriptsaysskipexisting): `ifNotExist()` hoặc `checkExist(false)`: đã có thứ cùng tên thì bỏ qua thay vì báo lỗi. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 67.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 70.** `PropertyForm form = ScriptForms.propertyKey(name, options);`: Vẫn đọc hết các lựa chọn dù sẽ bỏ qua, để lệnh viết sai vẫn bị báo.
- **Dòng 89.** `if (!skipExisting || !draft.hasIndex(name)) {`: Viết `ifNotExist()` thì có rồi là thôi.
- **Dòng 90.** [`SchemaDraft.addIndex`](luat.md#schemadraftaddindex): Đúng một trong hai tên loại có giá trị, tên kia là null.

### `SchemaScript.saysSkipExisting`

`ifNotExist()` hoặc `checkExist(false)`: đã có thứ cùng tên thì bỏ qua thay vì báo lỗi.

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 98
private static boolean saysSkipExisting(ScriptCall call) {
    return call.name().equals("ifNotExist") || call.name().equals("checkExist") && !call.flag();
}
```

### `SchemaScript.isAboutExisting`

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 102
private static boolean isAboutExisting(ScriptCall call) {
    return call.name().equals("ifNotExist") || call.name().equals("checkExist");
}
```

### `SchemaScript.append`

Thêm vào thứ đang có: thuộc tính, thông tin tự đặt, thời hạn, tên hiện trên hình.

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply).*

```java 109
private static void append(ScriptCall head, String name, List<ScriptCall> options, SchemaDraft draft) {
    switch (head.name()) {
        case "propertyKey" -> draft.changePropertyKey(name, appendToProperty(options));
        case "vertexLabel" -> draft.changeVertexLabel(name, appendToLabel(options));
        case "edgeLabel" -> draft.changeEdgeLabel(name, appendToLabel(options));
        default -> throw head.unknown();
    }
}
```

### `SchemaScript.appendToProperty`

*Ai gọi: [`SchemaScript.append`](#schemascriptappend).*

```java 118
private static ChangePropertyForm appendToProperty(List<ScriptCall> options) {
    Map<String, Object> userData = new LinkedHashMap<>();
    for (ScriptCall call : options) {
        if (!call.name().equals("userdata")) {
            throw call.unknown();
        }
        call.addTo(userData);
    }
    return new ChangePropertyForm(userData, List.of());
}
```

- **Dòng 124.** [`ScriptCall.addTo`](#scriptcalladdto): Đưa một mục của thông tin tự đặt vào `userData`.
- **Dòng 126.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `SchemaScript.appendToLabel`

*Ai gọi: [`SchemaScript.append`](#schemascriptappend).*

```java 129
private static ChangeForm appendToLabel(List<ScriptCall> options) {
    List<String> added = List.of();
    List<String> nullable = List.of();
    List<String> displayFields = List.of();
    Long ttl = null;
    String ttlStartTime = null;
    Map<String, Object> userData = new LinkedHashMap<>();
    for (ScriptCall call : options) {
        switch (call.name()) {
            case "userdata" -> call.addTo(userData);
            case "properties" -> added = call.texts();
            case "nullableKeys" -> nullable = call.texts();
            case "displayFields" -> displayFields = call.texts();
            case "ttl" -> ttl = call.number();
            case "ttlStartTime" -> ttlStartTime = call.text();
            default -> throw call.unknown();
        }
    }
    List<String> addedNullable = new ArrayList<>(nullable);
    addedNullable.retainAll(added);
    // Để trống được một thuộc tính đang bắt buộc thì cũng là thêm vào.
    List<String> loosened = new ArrayList<>(nullable);
    loosened.removeAll(added);
    return new ChangeForm(
            ScriptForms.style(displayFields),
            ScriptForms.uses(added, addedNullable),
            List.of(),
            List.of(),
            loosened,
            ttl,
            ttlStartTime,
            userData,
            List.of());
}
```

- **Dòng 150.** `List<String> loosened`: Một chữ `nullableKeys` có hai nghĩa: thuộc tính vừa thêm được để trống, hoặc thuộc tính đang bắt buộc từ nay được để trống. Dòng này tách nghĩa thứ hai.

### `SchemaScript.eliminate`

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply).*

```java 166
private static void eliminate(ScriptCall head, String name, List<ScriptCall> options, SchemaDraft draft) {
    List<String> removed = userDataNames(options);
    ChangeForm change = new ChangeForm(null, List.of(), List.of(), List.of(), List.of(), null, null, null, removed);
    switch (head.name()) {
        case "propertyKey" -> draft.changePropertyKey(name, new ChangePropertyForm(Map.of(), removed));
        case "vertexLabel" -> draft.changeVertexLabel(name, change);
        case "edgeLabel" -> draft.changeEdgeLabel(name, change);
        default -> throw head.unknown();
    }
}
```

- **Dòng 167.** [`SchemaScript.userDataNames`](#schemascriptuserdatanames): HugeGraph viết `userdata('tên', giá trị)` cả khi bỏ, giá trị ở đó không có nghĩa gì.
- **Dòng 170.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `SchemaScript.userDataNames`

HugeGraph viết `userdata('tên', giá trị)` cả khi bỏ, giá trị ở đó không có nghĩa gì.

*Ai gọi: [`SchemaScript.eliminate`](#schemascripteliminate).*

```java 178
private static List<String> userDataNames(List<ScriptCall> options) {
    List<String> names = new ArrayList<>();
    for (ScriptCall call : options) {
        boolean named = !call.args().isEmpty() && call.args().getFirst() instanceof String;
        if (!call.name().equals("userdata") || !named) {
            throw call.unknown();
        }
        names.add((String) call.args().getFirst());
    }
    return names;
}
```

### `SchemaScript.remove`

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply).*

```java 190
private static void remove(ScriptCall head, String name, SchemaDraft draft) {
    switch (head.name()) {
        case "propertyKey" -> draft.removePropertyKey(name);
        case "vertexLabel" -> draft.removeVertexLabel(name);
        case "edgeLabel" -> draft.removeEdgeLabel(name);
        case "indexLabel" -> draft.removeIndex(name);
        default -> throw head.unknown();
    }
}
```

- **Dòng 196.** `default -> throw head.unknown();`: Báo lỗi kèm tên đã gõ và số dòng.

## `SchemaScriptParser.java`

*Lớp, 158 dòng, `schema/script/SchemaScriptParser.java`.*

Đọc câu lệnh schema thành từng lệnh, mỗi lệnh là một chuỗi lời gọi nối nhau. Chỉ xem chữ viết có đúng cách không, chưa cần biết từng lời gọi nghĩa là gì.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Mẫu chữ: `Matcher` (đang dò mẫu trên một đoạn chữ), `Pattern` (mẫu chữ đã biên dịch).

### Khai báo

```java 15
final class SchemaScriptParser {
    private static final int LONGEST = 1_000_000;
    private static final Pattern TOKEN = Pattern.compile("""
            (?<skip>\\s++|//[^\\n]*+|/\\*.*?\\*/)\
            |'(?<single>[^'\\\\]*+(?:\\\\.[^'\\\\]*+)*+)'\
            |"(?<double>[^"\\\\]*+(?:\\\\.[^"\\\\]*+)*+)"\
            |(?<number>-?\\d{1,18})[lL]?\
            |(?<word>[A-Za-z_]\\w*+)\
            |(?<symbol>[().,;])""", Pattern.DOTALL);
```

- **Dòng 17.** `private static final Pattern TOKEN`: Một biểu thức chính quy có nhóm mang tên: `skip` là khoảng trắng và ghi chú, `single` và `double` là chuỗi trong nháy, `number`, `word`, `symbol`. Dấu `*+` là lặp *không quay lui*: gặp chuỗi dài hỏng thì báo lỗi ngay, không thử đi thử lại hàng triệu cách. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần. `"""`: chuỗi viết trên nhiều dòng.
- **Dòng 28.** `tokens`: danh sách có thứ tự.

### `SchemaScriptParser.Token`

`value` là String có dấu nháy, Long, hoặc null khi là từ hay ký hiệu.

```java 26
private record Token(String text, Object value, int line) {}
```

- **Dòng 26.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `SchemaScriptParser.parse`

*Ai gọi: [`SchemaScript.run`](#schemascriptrun).*

```java 35
static List<List<ScriptCall>> parse(String script) {
    check(script != null && !script.isBlank(), "Chưa có câu lệnh khai báo cấu trúc nào");
    check(script.length() <= LONGEST, "Câu lệnh khai báo cấu trúc dài quá một triệu ký tự");
    SchemaScriptParser parser = new SchemaScriptParser(split(script));
    List<List<ScriptCall>> statements = new ArrayList<>();
    while (parser.next < parser.tokens.size()) {
        List<ScriptCall> calls = parser.statement();
        if (!calls.isEmpty()) {
            statements.add(calls);
        }
    }
    return statements;
}
```

- **Dòng 36.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 41.** [`SchemaScriptParser.statement`](#schemascriptparserstatement): `[graph.]schema[()].gọi(…).gọi(…)…[;]`

### `SchemaScriptParser.split`

*Ai gọi: [`SchemaScriptParser.parse`](#schemascriptparserparse).*

```java 51
private static List<Token> split(String script) {
    List<Token> tokens = new ArrayList<>();
    Matcher matcher = TOKEN.matcher(script);
    int at = 0;
    int line = 1;
    while (at < script.length()) {
        matcher.region(at, script.length());
        if (!matcher.lookingAt()) {
            String strange = script.substring(at, Math.min(at + 20, script.length()));
            throw bad("Dòng %d: không hiểu từ chỗ %s", line, strange.strip());
        }
        if (matcher.group("skip") == null) {
            tokens.add(token(matcher, line));
        }
        line += (int) matcher.group().chars().filter(c -> c == '\n').count();
        at = matcher.end();
    }
    return tokens;
}
```

- **Dòng 53.** `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.
- **Dòng 59.** `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 60.** `lookingAt` đòi khớp ngay từ vị trí đang đứng. Không mảnh nào khớp thì báo lỗi kèm 20 ký tự kế tiếp. `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 62.** `group` của `Matcher`: đoạn chữ khớp với phần trong ngoặc của mẫu.
- **Dòng 65.** Đếm dấu xuống dòng trong mảnh vừa cắt, để luôn biết đang ở dòng mấy. `chars` của `String`: đi qua từng ký tự.

### `SchemaScriptParser.token`

*Ai gọi: [`SchemaScriptParser.split`](#schemascriptparsersplit).*

```java 71
private static Token token(Matcher matcher, int line) {
    String text = matcher.group();
    if (matcher.group("number") != null) {
        return new Token(text, Long.valueOf(matcher.group("number")), line);
    }
    if (matcher.group("single") != null || matcher.group("double") != null) {
        return new Token(text, unquoted(text, line), line);
    }
    return new Token(text, null, line);
}
```

### `SchemaScriptParser.unquoted`

*Ai gọi: [`SchemaScriptParser.token`](#schemascriptparsertoken).*

```java 82
private static String unquoted(String text, int line) {
    String inside = text.substring(1, text.length() - 1);
    try {
        return inside.replace("\\$", "$").translateEscapes();
    } catch (IllegalArgumentException e) {
        throw bad("Dòng %d: chuỗi %s có ký tự sau dấu \\ không hợp lệ", line, text);
    }
}
```

### `SchemaScriptParser.statement`

`[graph.]schema[()].gọi(…).gọi(…)…[;]`

Viết theo kiểu *recursive descent*: mỗi hàm đọc một phần của ngữ pháp, `accept` là "nếu có thì ăn", `expect` là "bắt buộc phải có".

*Ai gọi: [`SchemaScriptParser.parse`](#schemascriptparserparse).*

```java 94
private List<ScriptCall> statement() {
    if (accept(";")) {
        return List.of();
    }
    if (accept("graph")) {
        expect(".");
    }
    expect("schema");
    if (accept("(")) {
        expect(")");
    }
    List<ScriptCall> calls = new ArrayList<>();
    while (accept(".")) {
        Token name = take();
        calls.add(new ScriptCall(name.text(), arguments(), name.line()));
    }
    accept(";");
    return calls;
}
```

### `SchemaScriptParser.arguments`

*Ai gọi: [`SchemaScriptParser.statement`](#schemascriptparserstatement).*

```java 114
private List<Object> arguments() {
    List<Object> args = new ArrayList<>();
    expect("(");
    while (!accept(")")) {
        if (!args.isEmpty()) {
            expect(",");
        }
        args.add(argument(take()));
    }
    return args;
}
```

### `SchemaScriptParser.argument`

*Ai gọi: [`SchemaScriptParser.arguments`](#schemascriptparserarguments).*

```java 126
private static Object argument(Token token) {
    if (token.value() != null) {
        return token.value();
    }
    return switch (token.text()) {
        case "true" -> true;
        case "false" -> false;
        default -> throw bad("Dòng %d: không hiểu '%s'", token.line(), token.text());
    };
}
```

### `SchemaScriptParser.take`

*Ai gọi: [`SchemaScriptParser.statement`](#schemascriptparserstatement), [`SchemaScriptParser.arguments`](#schemascriptparserarguments), [`SchemaScriptParser.expect`](#schemascriptparserexpect).*

```java 137
private Token take() {
    check(next < tokens.size(), "Câu lệnh khai báo cấu trúc bị thiếu phần cuối");
    return tokens.get(next++);
}
```

### `SchemaScriptParser.isSymbol`

*Ai gọi: [`SchemaScriptParser.accept`](#schemascriptparseraccept), [`SchemaScriptParser.expect`](#schemascriptparserexpect).*

```java 142
private static boolean isSymbol(Token token, String text) {
    return token.value() == null && token.text().equals(text);
}
```

### `SchemaScriptParser.accept`

*Ai gọi: [`SchemaScriptParser.statement`](#schemascriptparserstatement), [`SchemaScriptParser.arguments`](#schemascriptparserarguments).*

```java 146
private boolean accept(String text) {
    if (next < tokens.size() && isSymbol(tokens.get(next), text)) {
        next++;
        return true;
    }
    return false;
}
```

### `SchemaScriptParser.expect`

*Ai gọi: [`SchemaScriptParser.statement`](#schemascriptparserstatement), [`SchemaScriptParser.arguments`](#schemascriptparserarguments).*

```java 154
private void expect(String text) {
    Token token = take();
    check(isSymbol(token, text), "Dòng %d: cần '%s' nhưng gặp %s", token.line(), text, token.text());
}
```

### `SchemaScriptParser.tokens`

```java 28
private final List<Token> tokens;
```

- **Dòng 28.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `SchemaScriptParser.next`

```java 29
private int next;
```

### `SchemaScriptParser.SchemaScriptParser`

```java 31
private SchemaScriptParser(List<Token> tokens) {
    this.tokens = tokens;
}
```

- **Dòng 32.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

## `SchemaScriptWriter.java`

*Lớp, 172 dòng, `schema/script/SchemaScriptWriter.java`.*

Viết cả schema thành câu lệnh. Chạy lại trên đồ thị trống thì được đúng các khai báo này, trừ màu sắc, cỡ chữ và những thông tin tự đặt không phải là chữ, số nguyên hay đúng sai.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Property`](kieu.md#propertyjava), [`PropertyKey`](kieu.md#propertykeyjava), [`PropertyKey.AggregateType`](kieu.md#propertykeyjava), [`PropertyKey.Cardinality`](kieu.md#propertykeyjava), [`PropertyKey.WriteType`](kieu.md#propertykeyjava), [`Schema`](kieu.md#schemajava), [`Status`](kieu.md#statusjava), [`VertexLabel`](kieu.md#vertexlabeljava).

### Khai báo

```java 21
public final class SchemaScriptWriter {
    private final StringBuilder out = new StringBuilder();

    private SchemaScriptWriter() {}
```

### `SchemaScriptWriter.write`

*Ai gọi: [`SchemaService.script`](dich-vu.md#schemaservicescript). Kiểm thử gọi thẳng: `OlapTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 26
public static String write(Schema schema) {
    SchemaScriptWriter writer = new SchemaScriptWriter();
    schema.properties().forEach(writer::propertyKey);
    schema.vertexLabels().forEach(writer::vertexLabel);
    // Loại cha phải có trước loại con.
    for (EdgeLabel label : schema.edgeLabels()) {
        if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
            writer.parentEdgeLabel(label);
        }
    }
    for (EdgeLabel label : schema.edgeLabels()) {
        if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
            writer.edgeLabel(label);
        }
    }
    schema.vertexLabels().forEach(label -> writer.indexes("onV", label));
    schema.edgeLabels().forEach(label -> writer.indexes("onE", label));
    return writer.out.toString();
}
```

- **Dòng 28.** `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 29.** [`Schema.vertexLabels`](kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 31.** [`Schema.edgeLabels`](kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `SchemaScriptWriter.propertyKey`

*Ai gọi: [`SchemaScriptWriter.write`](#schemascriptwriterwrite).*

```java 46
private void propertyKey(PropertyKey key) {
    begin("propertyKey", key.name());
    call(ScriptWords.of(key.dataType()));
    if (key.cardinality() != Cardinality.SINGLE) {
        call(ScriptWords.of(key.cardinality()));
    }
    if (key.aggregateType() != AggregateType.NONE) {
        call(ScriptWords.of(key.aggregateType()));
    }
    if (key.writeType() != WriteType.OLTP) {
        call("writeType", key.writeType().name());
    }
    userData(key.userData());
    end();
}
```

### `SchemaScriptWriter.vertexLabel`

*Ai gọi: [`SchemaScriptWriter.write`](#schemascriptwriterwrite).*

```java 62
private void vertexLabel(VertexLabel label) {
    begin("vertexLabel", label.name());
    call(ScriptWords.of(label.idStrategy()));
    commonOptions(label, label.openLabelIndex());
    callIfAny("primaryKeys", label.primaryKeys());
    callIfAny("displayFields", label.displayFields());
    end();
}
```

- **Dòng 67.** [`VertexLabel.displayFields`](kieu.md#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.

### `SchemaScriptWriter.parentEdgeLabel`

*Ai gọi: [`SchemaScriptWriter.write`](#schemascriptwriterwrite).*

```java 71
private void parentEdgeLabel(EdgeLabel label) {
    begin("edgeLabel", label.name());
    call("asBase");
    userData(label.userData());
    end();
}
```

### `SchemaScriptWriter.edgeLabel`

*Ai gọi: [`SchemaScriptWriter.write`](#schemascriptwriterwrite).*

```java 78
private void edgeLabel(EdgeLabel label) {
    begin("edgeLabel", label.name());
    if (label.parentLabel() != null) {
        call("withBase", label.parentLabel());
    }
    call("link", label.sourceLabel(), label.targetLabel());
    if (label.linkMultiTimes()) {
        call("multiTimes");
    }
    commonOptions(label, label.openLabelIndex());
    callIfAny("sortKeys", label.sortKeys());
    end();
}
```

### `SchemaScriptWriter.commonOptions`

*Ai gọi: [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`SchemaScriptWriter.edgeLabel`](#schemascriptwriteredgelabel).*

```java 92
private void commonOptions(Label label, boolean labelIndex) {
    callIfAny("properties", label.properties().stream().map(Property::name).toList());
    callIfAny(
            "nullableKeys",
            label.properties().stream()
                    .filter(Property::nullable)
                    .map(Property::name)
                    .toList());
    if (!labelIndex) {
        out.append(".enableLabelIndex(false)");
    }
    if (label.ttl() > 0) {
        out.append(".ttl(").append(label.ttl()).append("L)");
    }
    if (label.ttlStartTime() != null) {
        call("ttlStartTime", label.ttlStartTime());
    }
    userData(label.userData());
}
```

- **Dòng 93.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 101.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.
- **Dòng 103.** [`Label.ttl`](kieu.md#labeljava): Thời hạn sống tính bằng mili giây, 0 là không hết hạn.
- **Dòng 106.** [`Label.ttlStartTime`](kieu.md#labeljava): Thuộc tính ngày giờ dùng làm mốc tính thời hạn.
- **Dòng 109.** [`Label.userData`](kieu.md#labeljava): Thông tin tự đặt, máy chủ chỉ giữ hộ.

### `SchemaScriptWriter.indexes`

Chiều ngược lại: từ schema viết ra kịch bản.

*Ai gọi: [`SchemaScriptWriter.write`](#schemascriptwriterwrite).*

```java 112
private void indexes(String on, Label label) {
    for (Index index : label.propertyIndexes()) {
        if (index.status() == Status.DELETING) {
            continue;
        }
        begin("indexLabel", index.name());
        call(on, label.name());
        callIfAny("by", index.fields());
        call(ScriptWords.of(index.type()));
        userData(index.userData());
        end();
    }
}
```

- **Dòng 114.** `if (index.status() == Status.DELETING) {`: Đang bị xóa thì đừng viết ra, kẻo chạy lại kịch bản là nó sống lại.
- **Dòng 115.** `continue`: bỏ qua phần còn lại, sang phần tử kế.

### `SchemaScriptWriter.userData`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`SchemaScriptWriter.parentEdgeLabel`](#schemascriptwriterparentedgelabel), [`SchemaScriptWriter.commonOptions`](#schemascriptwritercommonoptions), [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes).*

```java 126
private void userData(Map<String, Object> userData) {
    userData.forEach((name, value) -> {
        if (value instanceof String text) {
            call("userdata", name, text);
        } else if (value instanceof Integer || value instanceof Long || value instanceof Boolean) {
            out.append(".userdata(")
                    .append(quote(name))
                    .append(", ")
                    .append(value)
                    .append(')');
        }
    });
}
```

- **Dòng 127.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 128.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `SchemaScriptWriter.begin`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`SchemaScriptWriter.parentEdgeLabel`](#schemascriptwriterparentedgelabel), [`SchemaScriptWriter.edgeLabel`](#schemascriptwriteredgelabel), [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes).*

```java 142
private void begin(String what, String name) {
    out.append("graph.schema()");
    call(what, name);
}
```

### `SchemaScriptWriter.end`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`SchemaScriptWriter.parentEdgeLabel`](#schemascriptwriterparentedgelabel), [`SchemaScriptWriter.edgeLabel`](#schemascriptwriteredgelabel), [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes).*

```java 147
private void end() {
    out.append(".ifNotExist().create();\n");
}
```

### `SchemaScriptWriter.callIfAny`

*Ai gọi: [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`SchemaScriptWriter.edgeLabel`](#schemascriptwriteredgelabel), [`SchemaScriptWriter.commonOptions`](#schemascriptwritercommonoptions), [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes).*

```java 151
private void callIfAny(String name, List<String> args) {
    if (!args.isEmpty()) {
        call(name, args.toArray(String[]::new));
    }
}
```

### `SchemaScriptWriter.call`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`SchemaScriptWriter.parentEdgeLabel`](#schemascriptwriterparentedgelabel), [`SchemaScriptWriter.edgeLabel`](#schemascriptwriteredgelabel), [`SchemaScriptWriter.commonOptions`](#schemascriptwritercommonoptions), [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes) và 3 chỗ khác.*

```java 157
private void call(String name, String... args) {
    out.append('.').append(name).append('(');
    for (int i = 0; i < args.length; i++) {
        out.append(i == 0 ? "" : ", ").append(quote(args[i]));
    }
    out.append(')');
}
```

- **Dòng 157.** `kiểu... x`: nhận bao nhiêu giá trị cũng được, bên trong là một mảng.
- **Dòng 160.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `SchemaScriptWriter.quote`

*Ai gọi: [`SchemaScriptWriter.userData`](#schemascriptwriteruserdata), [`SchemaScriptWriter.call`](#schemascriptwritercall).*

```java 165
private static String quote(String text) {
    String escaped = text.replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "\\r");
    return "'" + escaped + "'";
}
```

## `ScriptCall.java`

*Record, 58 dòng, `schema/script/ScriptCall.java`.*

Một lần gọi trong câu lệnh schema, ví dụ `properties('tên', 'tuổi')`.

- `args`: mỗi phần là String, Long hoặc Boolean
- `line`: dòng thứ mấy trong câu lệnh, để báo lỗi

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 16
record ScriptCall(String name, List<Object> args, int line) {
```

### `ScriptCall.text`

Đối số duy nhất, là một chuỗi.

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply), [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptForms.LabelOptions.accepts`](#scriptformslabeloptionsaccepts), [`ScriptForms.edgeLabel`](#scriptformsedgelabel), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 18
String text() {
    List<String> texts = texts();
    check(texts.size() == 1, "%s() cần đúng một chuỗi", name);
    return texts.getFirst();
}
```

- **Dòng 20.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `ScriptCall.texts`

*Ai gọi: [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptCall.text`](#scriptcalltext), [`ScriptForms.LabelOptions.accepts`](#scriptformslabeloptionsaccepts), [`ScriptForms.vertexLabel`](#scriptformsvertexlabel), [`ScriptForms.edgeLabel`](#scriptformsedgelabel), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 24
List<String> texts() {
    return args.stream().map(this::asText).toList();
}
```

### `ScriptCall.asText`

*Ai gọi: [`ScriptCall.texts`](#scriptcalltexts).*

```java 28
private String asText(Object arg) {
    if (arg instanceof String text) {
        return text;
    }
    throw bad("%s() chỉ nhận chuỗi", name);
}
```

### `ScriptCall.number`

*Ai gọi: [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptForms.LabelOptions.accepts`](#scriptformslabeloptionsaccepts).*

```java 35
long number() {
    if (args.size() == 1 && args.getFirst() instanceof Long number) {
        return number;
    }
    throw bad("%s() cần đúng một số", name);
}
```

### `ScriptCall.flag`

*Ai gọi: [`SchemaScript.saysSkipExisting`](#schemascriptsaysskipexisting), [`ScriptForms.LabelOptions.accepts`](#scriptformslabeloptionsaccepts), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 42
boolean flag() {
    if (args.size() == 1 && args.getFirst() instanceof Boolean flag) {
        return flag;
    }
    throw bad("%s() cần true hoặc false", name);
}
```

### `ScriptCall.addTo`

Đưa một mục của thông tin tự đặt vào `userData`.

*Ai gọi: [`SchemaScript.appendToProperty`](#schemascriptappendtoproperty), [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptForms.LabelOptions.accepts`](#scriptformslabeloptionsaccepts), [`ScriptForms.propertyKey`](#scriptformspropertykey), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 50
void addTo(Map<String, Object> userData) {
    check(args.size() == 2 && args.getFirst() instanceof String, "%s() cần một tên và một giá trị", name);
    userData.put((String) args.getFirst(), args.getLast());
}
```

### `ScriptCall.unknown`

*Ai gọi: [`SchemaScript.apply`](#schemascriptapply), [`SchemaScript.create`](#schemascriptcreate), [`SchemaScript.append`](#schemascriptappend), [`SchemaScript.appendToProperty`](#schemascriptappendtoproperty), [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`SchemaScript.eliminate`](#schemascripteliminate) và 5 chỗ khác.*

```java 55
DomainException unknown() {
    return bad("không hiểu lệnh %s()", name);
}
```

## `ScriptForms.java`

*Lớp, 202 dòng, `schema/script/ScriptForms.java`.*

Đổi các lời gọi của một lệnh `create()` thành mẫu khai báo, giống hệt mẫu mà giao diện gửi lên.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`SchemaForms.EdgeForm`](luat.md#schemaformsjava), [`SchemaForms.IndexForm`](luat.md#schemaformsjava), [`SchemaForms.PropertyForm`](luat.md#schemaformsjava), [`SchemaForms.UseForm`](luat.md#schemaformsjava), [`SchemaForms.VertexForm`](luat.md#schemaformsjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`PropertyKey.AggregateType`](kieu.md#propertykeyjava), [`PropertyKey.Cardinality`](kieu.md#propertykeyjava), [`PropertyKey.DataType`](kieu.md#propertykeyjava), [`PropertyKey.WriteType`](kieu.md#propertykeyjava), [`VertexLabel.IdStrategy`](kieu.md#vertexlabeljava).

### Khai báo

```java 22
final class ScriptForms {
    private ScriptForms() {}
```

### `ScriptForms.LabelOptions`

Những lựa chọn mà loại đỉnh và loại cạnh đều có.

```java 26
private static final class LabelOptions {
    private List<String> properties = List.of();
    private List<String> nullable = List.of();
    private boolean labelIndex = true;
    private long ttl;
    private String ttlStartTime;
    private final Map<String, Object> userData = new LinkedHashMap<>();
```

- **Dòng 27.** `properties`: danh sách có thứ tự.
- **Dòng 32.** `userData`: bảng tra từ khóa ra giá trị.

### `ScriptForms.LabelOptions.accepts`

- Trả về: false nếu lời gọi này không phải lựa chọn chung, nơi gọi phải tự xử lý

*Ai gọi: [`ScriptForms.vertexLabel`](#scriptformsvertexlabel), [`ScriptForms.edgeLabel`](#scriptformsedgelabel).*

```java 35
private boolean accepts(ScriptCall call) {
    switch (call.name()) {
        case "properties" -> properties = call.texts();
        case "nullableKeys" -> nullable = call.texts();
        case "enableLabelIndex" -> labelIndex = call.flag();
        case "ttl" -> ttl = call.number();
        case "ttlStartTime" -> ttlStartTime = call.text();
        case "userdata" -> call.addTo(userData);
        default -> {
            return false;
        }
    }
    return true;
}
```

- **Dòng 41.** [`ScriptCall.text`](#scriptcalltext): Đối số duy nhất, là một chuỗi.
- **Dòng 42.** [`ScriptCall.addTo`](#scriptcalladdto): Đưa một mục của thông tin tự đặt vào `userData`.

### `ScriptForms.propertyKey`

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 51
static PropertyForm propertyKey(String name, List<ScriptCall> options) {
    DataType type = DataType.TEXT;
    Cardinality cardinality = Cardinality.SINGLE;
    AggregateType aggregate = AggregateType.NONE;
    WriteType writeType = WriteType.OLTP;
    Map<String, Object> userData = new LinkedHashMap<>();
    for (ScriptCall call : options) {
        switch (call.name()) {
            case "writeType" -> writeType = writeType(call);
            case "calcMax", "calcMin", "calcSum", "calcOld", "calcSet", "calcList" ->
                aggregate = ScriptWords.find(AggregateType.values(), ScriptWords::of, call);
            case "valueSingle", "valueList", "valueSet" ->
                cardinality = ScriptWords.find(Cardinality.values(), ScriptWords::of, call);
            case "userdata" -> call.addTo(userData);
            default -> type = ScriptWords.find(DataType.values(), ScriptWords::of, call);
        }
    }
    return new PropertyForm(name, type, cardinality, aggregate, writeType, userData);
}
```

- **Dòng 61.** [`ScriptWords.find`](#scriptwordsfind): Chiều ngược lại: tìm giá trị viết đúng như lời gọi này.

### `ScriptForms.writeType`

*Ai gọi: [`ScriptForms.propertyKey`](#scriptformspropertykey).*

```java 71
private static WriteType writeType(ScriptCall call) {
    for (WriteType type : WriteType.values()) {
        if (call.args().equals(List.of(type.name()))) {
            return type;
        }
    }
    throw call.unknown();
}
```

### `ScriptForms.vertexLabel`

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 80
static VertexForm vertexLabel(String name, List<ScriptCall> options) {
    LabelOptions common = new LabelOptions();
    IdStrategy strategy = null;
    List<String> primaryKeys = List.of();
    List<String> displayFields = List.of();
    for (ScriptCall call : options) {
        if (common.accepts(call)) {
            continue;
        }
        switch (call.name()) {
            case "primaryKeys" -> primaryKeys = call.texts();
            case "displayFields" -> displayFields = call.texts();
            default -> strategy = ScriptWords.find(IdStrategy.values(), ScriptWords::of, call);
        }
    }
    if (strategy == null) {
        strategy = primaryKeys.isEmpty() ? IdStrategy.AUTOMATIC : IdStrategy.PRIMARY_KEY;
    }
    return new VertexForm(
            name,
            strategy,
            uses(common.properties, common.nullable),
            primaryKeys,
            List.of(),
            common.labelIndex,
            common.ttl,
            common.ttlStartTime,
            style(displayFields),
            common.userData);
}
```

- **Dòng 95.** `if (strategy == null)`: Không nói cách đặt mã thì đoán: có khóa chính thì tính từ khóa chính, không có thì máy tự sinh.

### `ScriptForms.edgeLabel`

Đọc một dòng như:

```groovy
schema.edgeLabel("chuyển_tiền").link("tài_khoản", "tài_khoản").multiTimes().properties("số_tiền", "lúc").sortKeys("lúc").create()
```

Mỗi lần gọi sau dấu chấm là một [`ScriptCall`](#scriptcalljava). Hàm này đi qua từng cái và ghi vào biến tương ứng.

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 111
static EdgeForm edgeLabel(String name, List<ScriptCall> options) {
    LabelOptions common = new LabelOptions();
    EdgeLabel.Type type = EdgeLabel.Type.NORMAL;
    String parent = null;
    String source = null;
    String target = null;
    boolean multiTimes = false;
    List<String> sortKeys = List.of();
    for (ScriptCall call : options) {
        if (common.accepts(call)) {
            continue;
        }
        switch (call.name()) {
            case "asBase" -> type = EdgeLabel.Type.PARENT;
            case "withBase" -> {
                type = EdgeLabel.Type.SUB;
                parent = call.text();
            }
            case "sourceLabel" -> source = call.text();
            case "targetLabel" -> target = call.text();
            case "link" -> {
                check(call.args().size() == 2, "link() cần hai chuỗi: loại đỉnh nguồn và loại đỉnh đích");
                source = call.texts().getFirst();
                target = call.texts().getLast();
            }
            case "singleTime" -> multiTimes = false;
            case "multiTimes" -> multiTimes = true;
            case "sortKeys" -> sortKeys = call.texts();
            default -> throw call.unknown();
        }
    }
    List<UseForm> properties = uses(common.properties, common.nullable);
    return new EdgeForm(
            name,
            type,
            parent,
            source,
            target,
            multiTimes,
            properties,
            sortKeys,
            List.of(),
            common.labelIndex,
            common.ttl,
            common.ttlStartTime,
            null,
            common.userData);
}
```

- **Dòng 113.** `EdgeLabel.Type type = EdgeLabel.Type.NORMAL;`: Các biến đặt sẵn giá trị mặc định; không nhắc tới thì giữ nguyên.
- **Dòng 124.** `case "asBase" -> type = EdgeLabel.Type.PARENT;`: Loại cha: chỉ để gom nhóm, không có cạnh thật.
- **Dòng 125.** `case "withBase" -> {`: Loại con của một loại cha.
- **Dòng 131.** `case "link" -> {`: Viết gọn cho `sourceLabel` và `targetLabel`.
- **Dòng 132.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 137.** `case "multiTimes" -> multiTimes = true;`: Giữa hai đỉnh được có nhiều cạnh cùng loại, ví dụ chuyển tiền nhiều lần.
- **Dòng 138.** `case "sortKeys" -> sortKeys = call.texts();`: Thuộc tính phân biệt các cạnh đó với nhau.

### `ScriptForms.IndexOnLabel`

Khai báo một chỉ mục và loại chứa nó.

- `vertexLabel`: null nếu là chỉ mục của loại cạnh
- `edgeLabel`: null nếu là chỉ mục của loại đỉnh

```java 166
record IndexOnLabel(String vertexLabel, String edgeLabel, IndexForm form) {}
```

### `ScriptForms.indexLabel`

Đọc dòng như `schema.indexLabel("theo_tuổi").onV("người").by("tuổi").range().create()`.

*Ai gọi: [`SchemaScript.create`](#schemascriptcreate).*

```java 168
static IndexOnLabel indexLabel(String name, List<ScriptCall> options) {
    String vertexLabel = null;
    String edgeLabel = null;
    List<String> fields = List.of();
    Index.Type type = Index.Type.SECONDARY;
    boolean rebuild = true;
    Map<String, Object> userData = new LinkedHashMap<>();
    for (ScriptCall call : options) {
        switch (call.name()) {
            case "onV" -> vertexLabel = call.text();
            case "onE" -> edgeLabel = call.text();
            case "by" -> fields = call.texts();
            case "rebuild" -> rebuild = call.flag();
            case "userdata" -> call.addTo(userData);
            default -> type = ScriptWords.find(Index.Type.values(), ScriptWords::of, call);
        }
    }
    check(vertexLabel == null ^ edgeLabel == null, "chỉ mục cần onV() hoặc onE()");
    return new IndexOnLabel(vertexLabel, edgeLabel, new IndexForm(name, type, fields, userData, rebuild));
}
```

- **Dòng 172.** `Index.Type type = Index.Type.SECONDARY;`: Không nói gì thì là chỉ mục tra bằng đúng giá trị.
- **Dòng 182.** Còn lại phải là tên một loại chỉ mục: `range()`, `search()`, `unique()`… Không phải thì `find` báo lỗi.
- **Dòng 185.** `vertexLabel == null ^ edgeLabel == null`: `^` là "đúng một trong hai". Có cả hai hay không có cái nào đều sai.

### `ScriptForms.uses`

*Ai gọi: [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptForms.vertexLabel`](#scriptformsvertexlabel), [`ScriptForms.edgeLabel`](#scriptformsedgelabel).*

```java 189
static List<UseForm> uses(List<String> properties, List<String> nullable) {
    for (String name : nullable) {
        check(properties.contains(name), "nullableKeys(): '%s' không nằm trong properties()", name);
    }
    return properties.stream()
            .map(name -> new UseForm(name, nullable.contains(name)))
            .toList();
}
```

### `ScriptForms.style`

- Trả về: null nếu không chọn gì, tức là để nguyên hình thức đang có

*Ai gọi: [`SchemaScript.appendToLabel`](#schemascriptappendtolabel), [`ScriptForms.vertexLabel`](#scriptformsvertexlabel).*

```java 199
static Map<String, Object> style(List<String> displayFields) {
    return displayFields.isEmpty() ? null : Map.of("display_fields", displayFields);
}
```

## `ScriptWords.java`

*Lớp, 53 dòng, `schema/script/ScriptWords.java`.*

Mỗi giá trị trong schema ứng với từ nào trong câu lệnh, ví dụ `asText` là `DataType.TEXT`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Locale` (ngôn ngữ và vùng).
- Hàm truyền như giá trị: `Function` (một vào, một ra).

**Dùng của dự án:** [`Index`](kieu.md#indexjava), [`PropertyKey.AggregateType`](kieu.md#propertykeyjava), [`PropertyKey.Cardinality`](kieu.md#propertykeyjava), [`PropertyKey.DataType`](kieu.md#propertykeyjava), [`VertexLabel.IdStrategy`](kieu.md#vertexlabeljava).

### Khai báo

```java 12
final class ScriptWords {
    private ScriptWords() {}
```

### `ScriptWords.of`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`ScriptForms.propertyKey`](#scriptformspropertykey).*

```java 15
static String of(DataType type) {
    return type == DataType.UUID ? "asUUID" : "as" + camel(type);
}
```

- **Dòng 16.** [`ScriptWords.camel`](#scriptwordscamel): `CUSTOMIZE_STRING` thành `CustomizeString`.

### `ScriptWords.of (2)`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`ScriptForms.propertyKey`](#scriptformspropertykey).*

```java 19
static String of(Cardinality cardinality) {
    return "value" + camel(cardinality);
}
```

### `ScriptWords.of (3)`

*Ai gọi: [`SchemaScriptWriter.propertyKey`](#schemascriptwriterpropertykey), [`ScriptForms.propertyKey`](#scriptformspropertykey).*

```java 23
static String of(AggregateType type) {
    return "calc" + camel(type);
}
```

### `ScriptWords.of (4)`

*Ai gọi: [`SchemaScriptWriter.vertexLabel`](#schemascriptwritervertexlabel), [`ScriptForms.vertexLabel`](#scriptformsvertexlabel).*

```java 27
static String of(IdStrategy strategy) {
    return "use" + camel(strategy) + "Id";
}
```

### `ScriptWords.of (5)`

*Ai gọi: [`SchemaScriptWriter.indexes`](#schemascriptwriterindexes), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 31
static String of(Index.Type type) {
    return type.name().toLowerCase(Locale.ROOT);
}
```

- **Dòng 32.** `toLowerCase` của `String`: đổi về chữ thường.

### `ScriptWords.find`

Chiều ngược lại: tìm giá trị viết đúng như lời gọi này.

*Ai gọi: [`ScriptForms.propertyKey`](#scriptformspropertykey), [`ScriptForms.vertexLabel`](#scriptformsvertexlabel), [`ScriptForms.indexLabel`](#scriptformsindexlabel).*

```java 36
static <T> T find(T[] values, Function<T, String> word, ScriptCall call) {
    for (T value : values) {
        if (word.apply(value).equals(call.name()) && call.args().isEmpty()) {
            return value;
        }
    }
    throw call.unknown();
}
```

### `ScriptWords.camel`

`CUSTOMIZE_STRING` thành `CustomizeString`.

*Ai gọi: [`ScriptWords.of`](#scriptwordsof), [`ScriptWords.of`](#scriptwordsof-2), [`ScriptWords.of`](#scriptwordsof-3), [`ScriptWords.of`](#scriptwordsof-4).*

```java 46
private static String camel(Enum<?> value) {
    StringBuilder out = new StringBuilder();
    for (String word : value.name().split("_")) {
        out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
    }
    return out.toString();
}
```

- **Dòng 48.** `split` của `String`: cắt chuỗi tại dấu ngăn cách.

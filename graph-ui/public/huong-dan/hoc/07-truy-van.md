# Trang 7. Máy hiểu và chạy một câu hỏi thế nào

Bạn gõ:

```text
MATCH (a:người)-[:quen]->(b) WHERE a.tuổi > 24 RETURN b.tên
```

Với máy, đây chỉ là 60 ký tự. Trang này đi theo đúng 60 ký tự đó, từ lúc chúng còn là chữ tới lúc thành hai dòng kết quả `Bình` và `Chi`.

Đây cũng là phần mà mọi trình biên dịch, kể cả `javac`, làm theo cùng một cách. Hiểu nó một lần thì hiểu được SQL, Java, JSON, CSS được máy đọc ra sao.

```text
chữ ──> các từ ──> cây cú pháp ──> kiểm tra nghĩa ──> kế hoạch ──> chạy ──> các dòng
       Token       CypherParser          SemanticChecker           Planner      Interpreter
                                                                  PatternMatcher, Evaluator
```

| Chặng | Hỏi | Lớp | Gói |
|---|---|---|---|
| Tách từ | Có những từ nào? | `Token` | `query/cypher/syntax` |
| Phân tích cú pháp | Chúng ghép với nhau thế nào? | `CypherParser` → `Clause`, `Expr` | `query/cypher/syntax` |
| Kiểm tra nghĩa | Câu đúng ngữ pháp, nhưng có nghĩa không? | `SemanticChecker` | `query/cypher/check` |
| Lập kế hoạch | Làm theo thứ tự nào thì ít việc nhất? | `Planner` → `MatchPlan` | `query/cypher/plan` |
| Chạy | Lấy dữ liệu, tính, lọc | `Interpreter`, `PatternMatcher`, `Evaluator` | `query/cypher/run`, `match`, `eval` |

Chiều phụ thuộc cũng là một bài học thiết kế: `run` biết `plan`, `plan` biết `syntax`, còn `syntax` không biết ai. Nhờ vậy có thể đọc và thử bộ phân tích cú pháp mà không cần kho dữ liệu.

## 1. Tách từ

**Nói đơn giản.** Khi đọc "An quen Bình", mắt bạn không đọc từng chữ cái. Nó thấy ba từ. Bộ tách từ làm việc đó cho máy.

```text
MATCH  (  a  :  người  )  -  [  :  quen  ]  -  >  (  b  )  WHERE  a  .  tuổi  >  24  ...
từ     dấu từ dấu từ  dấu ...                                     từ dấu từ   dấu số
```

Mỗi từ là một `record`:

```java
// query/cypher/syntax/Token.java
public record Token(Kind kind, String text, int start, int end, int line, int column) {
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

Vì sao mỗi từ phải mang theo `line` và `column`? Vì người dùng sẽ gõ sai. Thử gõ `MATCH (a:người) RETRN a`, máy chủ trả lời:

```text
Câu Cypher sai ở dòng 1, ký tự 17: không hiểu 'RETRN' ở chỗ này
```

Không giữ vị trí từ bước đầu tiên thì mọi bước sau chỉ còn biết nói "câu sai".

Phần chính là một vòng lặp nhìn **ký tự đầu** rồi quyết định đang gặp loại từ nào:

```java
// query/cypher/syntax/Token.java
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
```

Ba chi tiết đáng học:

1. **`Character.isUnicodeIdentifierStart`** thay vì `c >= 'a' && c <= 'z'`. Chỉ một lựa chọn này quyết định câu hỏi viết được bằng tiếng Việt hay không: `người`, `tuổi`, `quen` đều là tên hợp lệ.
2. **`PAIRS` được thử trước `SINGLES`.** Gặp `<=` phải hiểu là một dấu "nhỏ hơn hoặc bằng", không phải hai dấu `<` và `=`. Quy tắc chung: luôn lấy từ **dài nhất** có thể.
3. **`1..3`** là khoảng từ 1 tới 3, không phải số `1.` theo sau là `.3`. Hàm `number()` nhìn thêm một ký tự sau dấu chấm trước khi quyết định.

## 2. Cây cú pháp

**Nói đơn giản.** "2 + 3 × 4" viết trên một dòng, nhưng trong đầu bạn nó có hình cái cây: nhân trước, cộng sau.

```text
      +
     / \
    2   ×
       / \
      3   4
```

Câu lệnh cũng vậy. Điều kiện `a.tuổi > 24` thành:

```text
BinaryOf(GT)
 ├── PropertyOf(key = "tuổi")
 │     └── Variable("a")
 └── Literal(24)
```

Mỗi nút là một `record`, và mọi loại nút nằm trong một `sealed interface`:

```java
// query/cypher/syntax/Expr.java
/** Cây cú pháp của một biểu thức. */
public sealed interface Expr {
// …
record Literal(Object value) implements Expr {}

// …
record Variable(String name) implements Expr {}

// …
record PropertyOf(Expr owner, String key) implements Expr {
    @Override
    public Expr map(UnaryOperator<Expr> change) {
        return new PropertyOf(change.apply(owner), key);
    }
}
// …
record BinaryOf(Binary operator, Expr left, Expr right) implements Expr {
    @Override
    public Expr map(UnaryOperator<Expr> change) {
        return new BinaryOf(operator, change.apply(left), change.apply(right));
    }
}
```

Trang 1 đã nói `sealed` nghĩa là "chỉ có đúng những loại này". Ở đây ta thấy nó đáng giá thế nào: `Evaluator.value` dùng `switch` trên `Expr` mà không có nhánh `default`. Ai thêm một loại nút mới mà quên dạy `Evaluator` cách tính, chương trình **không biên dịch được**. Trình biên dịch giữ hộ bạn danh sách việc phải làm.

Hàm `map` ở mỗi nút trả về một bản sao với các nút con đã đổi. Cây không bao giờ bị sửa tại chỗ. Nhờ vậy cùng một cây được nhiều luồng cùng đọc mà không cần khóa.

Các mệnh đề `MATCH`, `RETURN`, `CREATE`… cũng được làm y như thế, trong `Clause`.

## 3. Phân tích cú pháp: mỗi quy tắc một hàm

Cách viết này tên là **recursive descent** (đệ quy đi xuống). Quy tắc nào của ngôn ngữ thì có một hàm đúng tên đó. Đọc tên hàm là đọc được ngữ pháp:

```java
// query/cypher/syntax/ExpressionParser.java
Expr expression() {
    Expr left = exclusive();
    while (tokens.accept("OR")) {
        left = new BinaryOf(Binary.OR, left, exclusive());
    }
    return left;
}
// …
private Expr conjunction() {
    Expr left = negation();
    while (tokens.accept("AND")) {
        left = new BinaryOf(Binary.AND, left, negation());
    }
    return left;
}
// …
private Expr negation() {
    return tokens.accept("NOT") ? new UnaryOf(Unary.NOT, negation()) : comparison();
}
// …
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
// …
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

**Thứ tự ưu tiên nằm ở đâu?** Không có bảng ưu tiên nào cả. Nó nằm ở chỗ **ai gọi ai**: `expression` (OR) gọi xuống `exclusive` (XOR), rồi `conjunction` (AND), `negation` (NOT), `comparison`, `test`, `sum`, `product`, `power`, `signed`, `postfix`, cuối cùng là `atom`. Ai ở sâu hơn thì được ghép trước. Vì `sum` gọi `product`, phép nhân đã gói xong thành một cục trước khi phép cộng nhìn thấy nó.

**Vì sao trừ phải dùng vòng lặp?** `10 - 3 - 2` phải là 5. Vòng `while` gói dần từ trái: `(10 - 3) - 2`. Viết `left - sum()` bằng đệ quy sẽ ra `10 - (3 - 2) = 9`. Lỗi này rất nhiều người mắc khi tự viết máy tính lần đầu.

### Một lỗi thật từng có trong dự án

`(` mở đầu hai thứ khác nhau: một biểu thức trong ngoặc như `(1 + 2)`, hoặc một mẫu như `(a)-->(b)`. Bộ phân tích phải **đọc thử** như một mẫu, không phải thì quay lại đọc như biểu thức.

Nghe vô hại. Nhưng với `((((1))))`, mỗi lớp ngoặc lại đọc thử hai lần, mỗi lần đọc thử lại đi vào lớp bên trong hai lần. 40 lớp ngoặc là 2⁴⁰ lần đọc, tức là chạy hàng giờ. Một câu dài chưa tới 100 ký tự làm treo cả một luồng của máy chủ.

Cách sửa là **nhớ lại chỗ nào đã thử và hỏng**:

```java
// query/cypher/syntax/PatternParser.java
/** Đọc thử một mẫu có ít nhất một cạnh. Không phải mẫu thì quay lại chỗ cũ và trả về null. */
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

Một `BitSet` và hai dòng, từ 2ⁿ xuống n. Kỹ thuật này tên là **memoization** (ghi nhớ kết quả). Bài học lớn hơn: bất cứ chỗ nào đọc dữ liệu do người ngoài gửi vào, hãy hỏi "người ta cố tình gửi thứ tệ nhất thì sao?".

### Tự viết một cái

Chương trình dưới đây có đủ ba chặng: tách từ, dựng cây, tính cây. Nó hiểu được `tuổi`, số, `+ - *`, `>`, `AND`, `OR`, `NOT` và ngoặc.

```java
// Tự gõ: HoiDap.java
import java.util.*;

public class HoiDap {
    sealed interface Cay permits So, Ten, Hai, Khong {
    }

    record So(Object giaTri) implements Cay {
    }

    record Ten(String ten) implements Cay {
    }

    record Hai(String phep, Cay trai, Cay phai) implements Cay {
    }

    record Khong(Cay trong) implements Cay {
    }

    // ---- Tách từ ----
    static List<String> tach(String cau) {
        List<String> tu = new ArrayList<>();
        int at = 0;
        while (at < cau.length()) {
            int dau = at;
            char c = cau.charAt(at);
            if (Character.isWhitespace(c)) {
                at++;
                continue;
            }
            if (Character.isDigit(c)) while (at < cau.length() && Character.isDigit(cau.charAt(at))) at++;
            else if (Character.isLetter(c)) while (at < cau.length() && Character.isLetterOrDigit(cau.charAt(at))) at++;
            else at++;
            tu.add(cau.substring(dau, at));
        }
        return tu;
    }

    // ---- Dựng cây: mỗi quy tắc một hàm, yếu gọi mạnh ----
    private final List<String> tu;
    private int at;

    HoiDap(String cau) {
        tu = tach(cau);
    }

    boolean gap(String can) {
        if (at < tu.size() && tu.get(at).equalsIgnoreCase(can)) {
            at++;
            return true;
        }
        return false;
    }

    Cay hoac() {
        Cay trai = va();
        while (gap("OR")) trai = new Hai("OR", trai, va());
        return trai;
    }

    Cay va() {
        Cay trai = khong();
        while (gap("AND")) trai = new Hai("AND", trai, khong());
        return trai;
    }

    Cay khong() {
        return gap("NOT") ? new Khong(khong()) : soSanh();
    }

    Cay soSanh() {
        Cay trai = tong();
        return gap(">") ? new Hai(">", trai, tong()) : trai;
    }

    Cay tong() {
        Cay trai = tich();
        while (true) {
            if (gap("+")) trai = new Hai("+", trai, tich());
            else if (gap("-")) trai = new Hai("-", trai, tich());
            else return trai;
        }
    }

    Cay tich() {
        Cay trai = hat();
        while (gap("*")) trai = new Hai("*", trai, hat());
        return trai;
    }

    Cay hat() {
        if (gap("(")) {
            Cay trong = hoac();
            if (!gap(")")) throw new IllegalArgumentException("thiếu dấu ) ở từ thứ " + (at + 1));
            return trong;
        }
        if (at == tu.size()) throw new IllegalArgumentException("câu chưa viết xong");
        String nay = tu.get(at++);
        if (Character.isDigit(nay.charAt(0))) return new So(Long.valueOf(nay));
        if (Character.isLetter(nay.charAt(0))) return new Ten(nay);
        throw new IllegalArgumentException("không hiểu '" + nay + "' ở từ thứ " + at);
    }

    // ---- Tính cây. null nghĩa là "không biết" ----
    static Object tinh(Cay cay, Map<String, Object> dong) {
        return switch (cay) {
            case So so -> so.giaTri();
            case Ten ten -> dong.get(ten.ten());
            case Khong khong -> tinh(khong.trong(), dong) instanceof Boolean b ? !b : null;
            case Hai hai -> {
                Object a = tinh(hai.trai(), dong);
                Object b = tinh(hai.phai(), dong);
                yield switch (hai.phep()) {
                    case "AND" -> Boolean.FALSE.equals(a) || Boolean.FALSE.equals(b) ? (Object) false : a == null || b == null ? null : (Object) true;
                    case "OR" -> Boolean.TRUE.equals(a) || Boolean.TRUE.equals(b) ? (Object) true : a == null || b == null ? null : (Object) false;
                    default -> a == null || b == null ? null : switch (hai.phep()) {
                        case "+" -> (Object) ((long) a + (long) b);
                        case "-" -> (long) a - (long) b;
                        case "*" -> (long) a * (long) b;
                        default -> (long) a > (long) b;
                    };
                };
            }
        };
    }

    public static void main(String[] args) {
        System.out.println(tach("tuổi+1>25"));
        System.out.println(new HoiDap("tuổi + 1 > 25").hoac());
        Map<String, Object> an = Map.of("tuổi", 25L);
        Map<String, Object> khach = Map.of();
        for (String cau : List.of("2 + 3 * 4", "10 - 3 - 2", "(2 + 3) * 4", "tuổi > 24", "NOT tuổi > 24", "tuổi > 24 OR 1 > 0", "tuổi > 24 AND 0 > 1")) {
            System.out.println(cau + "  |  An: " + tinh(new HoiDap(cau).hoac(), an) + "  |  không rõ tuổi: " + tinh(new HoiDap(cau).hoac(), khach));
        }
        try {
            new HoiDap("(2 + 3").hoac();
        } catch (IllegalArgumentException e) {
            System.out.println("Lỗi: " + e.getMessage());
        }
    }
}
```

Kết quả:

```text
[tuổi, +, 1, >, 25]
Hai[phep=>, trai=Hai[phep=+, trai=Ten[ten=tuổi], phai=So[giaTri=1]], phai=So[giaTri=25]]
2 + 3 * 4  |  An: 14  |  không rõ tuổi: 14
10 - 3 - 2  |  An: 5  |  không rõ tuổi: 5
(2 + 3) * 4  |  An: 20  |  không rõ tuổi: 20
tuổi > 24  |  An: true  |  không rõ tuổi: null
NOT tuổi > 24  |  An: false  |  không rõ tuổi: null
tuổi > 24 OR 1 > 0  |  An: true  |  không rõ tuổi: true
tuổi > 24 AND 0 > 1  |  An: false  |  không rõ tuổi: false
Lỗi: thiếu dấu ) ở từ thứ 5
```

`CypherParser.java` của dự án dài hơn bảy trăm dòng, nhưng khung xương đúng là cái này.

## 4. Logic ba giá trị

Cột "không rõ tuổi" ở trên là một bẫy mà cả SQL lẫn Cypher đều có. Không biết tuổi của khách thì câu "khách có hơn 24 tuổi không" không phải *đúng*, cũng không phải *sai*, mà là **không biết** (`null`).

| Biểu thức | Kết quả | Vì sao |
|---|---|---|
| `null = null` | `null` | Hai người đều không rõ tuổi thì chưa chắc bằng tuổi |
| `null AND false` | `false` | Vế kia là gì thì cả câu cũng sai |
| `null OR true` | `true` | Vế kia là gì thì cả câu cũng đúng |
| `NOT null` | `null` | Không biết thì đảo lại vẫn không biết |

`WHERE` chỉ giữ những dòng **đúng**. Dòng "không biết" bị bỏ, giống dòng sai:

```java
// query/cypher/eval/Evaluator.java
/** Điều kiện có đúng không. Null, tức là không biết, thì coi như không. */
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

> **Hay nhầm.** `WHERE a.tuổi <> 25` không trả về người không có tuổi. Muốn lấy cả họ, viết `WHERE a.tuổi <> 25 OR a.tuổi IS NULL`. Lỗi này khiến báo cáo thiếu người mà không ai hay.

## 5. Kiểm tra nghĩa

"Cái bàn ăn quả chuối" đúng ngữ pháp mà vô nghĩa. Câu hỏi cũng thế:

| Câu | Ngữ pháp | Nghĩa | Máy chủ trả lời |
|---|---|---|---|
| `MATCH (a:người) RETURN b.tên` | đúng | sai | `Chưa có biến 'b'` |
| `MATCH (a:nguời) RETURN a` | đúng | sai | `Chưa khai báo loại đỉnh 'nguời'. Tên gần giống: 'người'` |
| `… WHERE a.tuoi > 3 …` | đúng | sai | `Chưa khai báo thuộc tính 'tuoi'. Tên gần giống: 'tuổi'` |

`SemanticChecker` đi khắp cây, mang theo `scope`: tập những biến đang thấy được.

```java
// query/cypher/check/SemanticChecker.java
public void verify(Expr expr, Map<String, VariableKind> scope, boolean aggregates) {
    switch (expr) {
        case Expr.Variable(String name) -> check(scope.containsKey(name), "Chưa có biến '%s'", name);
        case Expr.PropertyOf(Expr.Variable(String name), String key)
        when isElement(scope.get(name)) -> property(key);
```

Có hai quyết định thiết kế ở đây:

- **Kiểm tra trước khi chạy**, để câu sai không đọc một dòng dữ liệu nào, và câu ghi sai không ghi được nửa chừng.
- **Thuộc tính chưa khai báo thì báo lỗi, không trả về `null`.** Neo4j trả về `null`, vì ở đó thuộc tính không phải khai báo. Dự án này có khai báo cấu trúc, nên tên lạ gần như chắc chắn là gõ nhầm. Nói ngay thì người dùng đỡ mất nửa tiếng tìm xem vì sao kết quả rỗng.

## 6. Lập kế hoạch: cùng một câu, nhanh chậm khác nhau

**Nói đơn giản.** Tìm người quê ở một xã nhỏ. Cách một: gặp cả nghìn người trong công ty, hỏi quê từng người. Cách hai: tới xã đó, hỏi ai làm ở công ty này. Kết quả như nhau, công sức khác nhau trăm lần. Câu hỏi không nói phải làm cách nào. Bộ lập kế hoạch chọn.

Kiểm thử `PlanTest` dựng đúng cảnh đó: 3.000 người, 2 tỉnh, mỗi người ở một tỉnh, chỉ có 5 người ở Huế.

```java
// query/cypher/PlanTest.java
@DisplayName("QRY-10: bắt đầu từ chỗ ít dữ liệu hơn, dù câu viết ngược lại và không loại nào có chỉ mục")
void startsFromTheSmallSide() {
    Result result = run("PROFILE MATCH (n:người)-[:ở]->(t:tỉnh) WHERE t.tên STARTS WITH 'Hu' RETURN n.tên");
    assertThat(result.rows()).hasSize(5);
    assertThat(result.plan().steps().getFirst().detail()).contains("tỉnh");
    // Hai tỉnh, 5 cạnh, 5 người. Đi từ phía người thì phải đọc 3.000 người và 3.000 cạnh.
    assertThat(result.reads()).isLessThan(20);
}
```

Câu viết từ phía người trước, nhưng máy bắt đầu từ phía tỉnh, và đọc dưới 20 dòng thay vì khoảng 6.000. Người viết câu không cần biết điều đó.

### Nó chọn thế nào

```java
// query/cypher/plan/Planner.java
/**
// …
 * Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer). Có nhiều chỗ bắt đầu được thì mỗi chỗ được đi thử hết
 * mẫu trên giấy, với số dòng ước lượng từ kích cỡ thật của dữ liệu, rồi lấy cách phải đọc ít nhất. Chỉ có một cách đi
 * thì không hỏi kho gì cả.
 *
 * <p>Đường đi khi đọc code: {@link PlanDraft#complete} chọn từng bước, hỏi giá ở {@link CostEstimator}, còn lời khuyên
 * cho người viết câu thì {@link PlanAdvisor} gom.
 */
public final class Planner {
```

Chi phí của từng cách đọc nằm ở `AccessPathEstimator`:

```java
// query/cypher/plan/AccessPathEstimator.java
/**
 * Chi phí để đọc một dòng khi đọc liền một mạch, và khi phải nhảy tới từng đỉnh. Đo bằng SpeedCheck rồi làm tròn.
 */
static final double SCAN_COST = 1.5;

static final double POINT_COST = 3;
/** Mỗi lần tìm cả loại tốn thêm chừng này, để dữ liệu ít thì vẫn ưu tiên chỉ mục. */
private static final double START_COST = 20;
```

1. **Đếm.** `LabelSizes` hỏi kho: có khoảng bao nhiêu `người`, bao nhiêu `tỉnh`, bao nhiêu cạnh `ở`.
2. **Liệt kê** mọi chỗ bắt đầu được: từ `n`, từ `t`, hoặc từ chính cạnh `ở`.
3. **Đi thử trên giấy.** Mỗi chỗ bắt đầu được viết thành một bản kế hoạch nháp (`PlanDraft`) đi hết mẫu. Mỗi bước nhân số dòng ước lượng lên và cộng chi phí.
4. **Lấy bản rẻ nhất.**

```java
// query/cypher/plan/PlanDraft.java
/** Đi thử từng hướng trên một bản chép, rồi lấy hướng ít tốn nhất. */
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

Cách này tên là **cost-based optimization** (tối ưu theo chi phí). Các hệ quản trị cơ sở dữ liệu lớn như PostgreSQL cũng theo ý tưởng đó.

Tính thử bằng tay cho câu của `PlanTest`:

```java
// Tự gõ: ChonDuong.java
import java.util.Locale;

public class ChonDuong {
    static final double DOC_LIEN = 1.5, DI_CANH = 1.5, NHAY = 3;

    /** Đọc hết một loại đỉnh, lọc, rồi từ mỗi đỉnh còn lại đi theo cạnh. */
    static double chiPhi(String tu, double soDinh, double giuLai, double canhMoiDinh) {
        double conLai = soDinh * giuLai;
        double tong = soDinh * DOC_LIEN + conLai * (NHAY + canhMoiDinh * DI_CANH);
        System.out.println("Từ " + tu + ": đọc " + (long) soDinh + ", còn " + String.format(Locale.ROOT, "%.1f", conLai)
                + ", chi phí " + String.format(Locale.ROOT, "%.0f", tong));
        return tong;
    }

    public static void main(String[] args) {
        double tuNguoi = chiPhi("người", 3000, 1, 1);
        double tuTinh = chiPhi("tỉnh", 2, 0.1, 1500);
        System.out.println("Chọn: " + (tuNguoi < tuTinh ? "người" : "tỉnh"));
    }
}
```

Kết quả:

```text
Từ người: đọc 3000, còn 3000.0, chi phí 18000
Từ tỉnh: đọc 2, còn 0.2, chi phí 454
Chọn: tỉnh
```

Con số không cần đúng tuyệt đối. "Còn 0,2 tỉnh" nghe buồn cười, và thực tế là 1. Nhưng 454 so với 18.000 thì sai vài lần vẫn chọn đúng. **Ước lượng chỉ cần đủ tốt để xếp hạng.**

### Chỉ mục không phải lúc nào cũng được dùng

Đồ thị `hoc_tap` có chỉ mục `người_theo_tuổi`. Hỏi riêng đỉnh:

```text
EXPLAIN MATCH (a:người) WHERE a.tuổi > 24 RETURN a.tên

1  NodeIndexSeek: Tìm đỉnh nhờ chỉ mục    (a:người), chỉ mục 'người_theo_tuổi'
2  Filter: Lọc                            a.tuổi > 24
3  ProduceResults: Trả kết quả            a.tên
```

Thêm một cạnh vào câu:

```text
EXPLAIN MATCH (a:người)-[:quen]->(b) WHERE a.tuổi > 24 RETURN b.tên

1  RelationshipTypeScan: Đọc hết một loại cạnh    (a:người)-[:quen]->(b)
2  Filter: Lọc                                    a.tuổi > 24
3  ProduceResults: Trả kết quả                    b.tên
```

Lần này máy bỏ qua chỉ mục, đọc hết cạnh `quen`. Vì cả đồ thị chỉ có 3 cạnh. Đi qua chỉ mục rồi nhảy tới từng người còn tốn hơn. Thêm vài nghìn người vào thì kế hoạch sẽ khác.

> **Hay nhầm.** "Đã có chỉ mục mà máy không dùng, chắc là lỗi." Đa số trường hợp máy đúng: dữ liệu ít, hoặc điều kiện giữ lại gần hết. Đừng đoán, hãy xem `EXPLAIN`.

### Khi nào chỉ mục giúp được

`IndexHints` nhận ra điều kiện dạng *thuộc tính – phép so – giá trị*. Nó hiểu cả khi viết ngược, `24 < a.tuổi`:

```java
// query/cypher/plan/IndexHints.java
/** Khi thuộc tính nằm ở vế phải: {@code 5 < n.tuổi} là {@code n.tuổi > 5}. */
private static Operator backward(Binary operator) {
    return switch (operator) {
        case EQ -> Operator.EQ;
        case LT -> Operator.GT;
        case LTE -> Operator.GTE;
        case GT -> Operator.LT;
        case GTE -> Operator.LTE;
        case IN -> Operator.CONTAINS;
```

Còn `a.tuổi + 1 > 25` thì không khớp dạng nào, vì vế trái không phải một thuộc tính trơn. Hãy viết `a.tuổi > 24`.

Câu chậm vì thiếu chỉ mục thì `IndexAdvisor` viết luôn lệnh tạo chỉ mục cho bạn. Kiểm thử *"QRY-12"* làm đúng theo lời khuyên rồi kiểm tra câu nhanh lên thật.

## 7. Chạy: dây chuyền các nơi nhận

Mỗi mệnh đề thành một công nhân trên dây chuyền. Người trước đưa từng dòng cho người sau, không đợi gom đủ:

```java
// query/cypher/operator/RowConsumer.java
/** Nơi nhận các dòng mà mệnh đề phía trước đưa ra. Mỗi mệnh đề là một nơi nhận, nối thành chuỗi. */
public interface RowConsumer {
    /** Trả về false khi không cần thêm dòng nào nữa. */
    boolean row(Row row);

    /** Báo là đã hết dòng. Sau đó nơi nhận phải trở về như lúc đầu, vì {@code CALL { … }} dùng lại nó cho lượt sau. */
    default void end() {}
}

```

Điểm hay nhất là kiểu trả về `boolean`. Người sau trả về `false` nghĩa là "**đủ rồi, đừng đưa nữa**". Câu có `LIMIT 1` dừng ngay sau dòng đầu tiên, dù đồ thị có một tỷ cạnh.

```java
// Tự gõ: DayChuyen.java
import java.util.function.IntPredicate;

public class DayChuyen {
    interface Noi {
        boolean dong(int so);
    }

    static Noi loc(IntPredicate giu, Noi sau) {
        return so -> !giu.test(so) || sau.dong(so);
    }

    static Noi gioiHan(int nhieuNhat, Noi sau) {
        int[] da = {0};
        return so -> sau.dong(so) && ++da[0] < nhieuNhat;
    }

    public static void main(String[] args) {
        Noi in = so -> {
            System.out.println("  kết quả " + so);
            return true;
        };
        Noi dayChuyen = loc(so -> so % 7 == 0, gioiHan(2, in));
        int daDoc = 0;
        for (int so = 1; so <= 1_000_000; so++) {
            daDoc++;
            if (!dayChuyen.dong(so)) break;
        }
        System.out.println("Đọc " + daDoc + " trên 1000000");
    }
}
```

Kết quả:

```text
  kết quả 7
  kết quả 14
Đọc 14 trên 1000000
```

Có những công nhân buộc phải giữ hàng: `ORDER BY` không thể đưa ra dòng nhỏ nhất khi chưa thấy hết. Lớp `Sorting` làm khéo hơn khi có `LIMIT 10`: chỉ giữ số dòng cần dùng. Trong kế hoạch, bước đó mang tên `Top` thay vì `Sort`.

**Dây chuyền được dựng ngược từ cuối về đầu**, vì muốn tạo người trước thì phải biết người sau là ai. Trong `QueryPipeline`, mỗi mệnh đề nhận vào một `NextClause` và gọi `next.after(...)` để dựng phần đứng sau, rồi mới dựng bước của mình, chính là vì vậy.

### PatternMatcher: thử, đi tiếp, quay lại

`PatternMatcher` tìm chỗ khớp với mẫu bằng **quay lui** (backtracking): gán `a` là An, đi theo cạnh thấy Bình, gán `b` là Bình, đưa ra một dòng; quay lại, An còn cạnh nào nữa không? Hết thì thử `a` là người tiếp theo.

`Filter` được xếp **ngay khi đủ biến để kiểm tra**. Biết `a` là đã kiểm tra được `a.tuổi > 24`, khỏi đi tiếp từ người không đạt. Đây là mẹo rẻ và lời nhất của mọi bộ tối ưu, tên là *predicate pushdown*.

## 8. Đo thật: PROFILE

`EXPLAIN` chỉ xem kế hoạch, không chạy. `PROFILE` chạy thật và đo từng bước. Đây là kết quả thật trên `hoc_tap`:

| Bước | Đoán | Thật | Đọc |
|---|---|---|---|
| RelationshipTypeScan | 3 | 3 | 3 |
| Filter `a.tuổi > 24` | 2 | 2 | 3 |
| ProduceResults `b.tên` | 2 | 2 | 2 |

Đọc bảng này theo ba câu hỏi:

1. **Đoán và thật có lệch xa không?** Lệch hàng trăm lần thì máy đang chọn kế hoạch dựa trên số sai.
2. **Bước nào đọc nhiều nhất?** Sửa ở đó trước, đừng sửa chỗ khác.
3. **Có bước nào nhiều dòng rồi bị lọc gần hết không?** Có thì nên lọc sớm hơn, thường là bằng một chỉ mục.

Bước `Filter` đọc 3 lần vì phải mở thông tin của `a` để xem tuổi. Khi đi theo cạnh, máy mới chỉ biết ID (trang 5, mục đọc lười).

Đo thế nào cho đúng khi các bước **gọi lồng vào nhau**? Đồng hồ của bước ngoài không được tính cả giờ của bước trong:

```java
// query/cypher/profile/ProfileMeter.java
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

Mỗi lần chuyển bước, chốt sổ cho bước đang làm rồi mới bắt đầu tính cho bước mới. Nhờ vậy tổng các bước luôn đúng bằng cả câu, và kiểm thử *"QRY-11"* kiểm tra đúng điều đó.

## 9. Giới hạn: một câu không được giết cả máy chủ

Ai cũng có thể lỡ tay viết câu ghép mọi người với mọi người. Một nghìn người thành một triệu cặp, một triệu người thành một nghìn tỷ cặp.

| Giới hạn | Câu chạy trực tiếp | Câu chạy nền |
|---|---|---|
| Thời gian | 30 giây | 10 phút |
| Số lần đọc | 800.000 | 10 triệu |
| Số kết quả | 1.000 | 10.000 |

Ngoài ra `QueryMemory` đếm số byte mỗi câu đang giữ. `data.budget().step()` xuất hiện ở đầu `Evaluator.value`, tức là mọi phép tính đều đi qua chỗ kiểm tra. Một vòng lặp không có chỗ kiểm tra là một vòng lặp không ai dừng nổi.

## 10. Nhiều lõi cùng chạy một câu

`ParallelSegment` chia một đoạn câu cho nhiều luồng. Phần mở đầu của nó tóm tắt cả ý tưởng:

```java
// query/cypher/run/ParallelSegment.java
/**
// …
 * Một đoạn của câu mà nhiều luồng cùng làm được: từ lệnh đầu tới WITH hoặc RETURN đầu tiên phải gom các dòng lại một
 * chỗ. Mỗi luồng làm trọn đoạn này với một phần dữ liệu ({@link BranchRunner}), rồi luồng chính ghép kết quả theo đúng
 * thứ tự.
 *
 * <p>Luồng chính chạy {@link #row}, {@link #end}, {@link #work} và {@link #take}. Luồng giúp việc chỉ chạy
 * {@link Helper}.
 */
final class ParallelSegment implements RowConsumer, ParallelExecutor.Lead<List<Branch>, ParallelSegment.PartialResult> {
```

Khó nhất không phải là chia, mà là chia **đều**. Một người nổi tiếng có triệu cạnh nằm trọn trong phần của một luồng, thì ba luồng kia ngồi chơi. Cách của dự án: luồng đang bận thỉnh thoảng hỏi "có ai đang ngồi không không" (`Desk.hungry()`), có thì để lại phần chưa làm cho người khác (`Desk.leave()`). Cách này tên là **work sharing** (chia bớt việc). Java có sẵn một họ hàng của nó là `ForkJoinPool`, ở đó luồng rảnh tự đi lấy bớt việc của luồng bận, gọi là **work stealing**.

Kết quả vẫn phải ra **đúng thứ tự như khi chạy một luồng**. `ParallelQueryTest` canh giữ điều đó.

## 11. Gremlin: một ngôn ngữ, hai cách làm

Dự án hiểu cả Gremlin, ngôn ngữ dạng chuỗi lời gọi:

```text
g.V().hasLabel('người').has('tuổi', P.gt(24)).out('quen').values('tên')
```

Ở đây không tự viết bộ máy. Dự án dùng thư viện **TinkerPop**, chỉ viết phần nối nó với kho của mình: `GremlinGraph`, `GremlinVertex`, `GremlinEdge`. Đây là mẫu **Adapter** ở trang 4.

Nhưng để nguyên thì TinkerPop đọc **mọi** đỉnh rồi mới lọc. `SearchStrategy` thay hai bước "lấy hết" và "lọc" bằng một bước "tìm có điều kiện", để dùng được chỉ mục. Vậy là có hai con đường cho hai ngôn ngữ, và cả hai gặp nhau ở cùng một chỗ đọc kho, cùng một bộ kiểm tra quyền, cùng các giới hạn.

> **Bài học.** Tự viết khi nó là phần cốt lõi bạn muốn làm chủ. Dùng thư viện khi nó là chuẩn chung mà người ta đã làm tốt. Dự án này làm cả hai, mỗi thứ một chỗ.

## 12. Kiểm thử một bộ máy truy vấn

Không thể nghĩ ra hết mọi câu. `RandomPatternTest` để máy tự nghĩ:

```java
// query/cypher/RandomPatternTest.java
/** Tìm những mẫu ngẫu nhiên, rồi so với cách chậm mà chắc: thử mọi cách gán đỉnh và cạnh vào mẫu. */
@AppTest
class RandomPatternTest {
    private static final int VERTICES = 6;
    private static final int EDGES = 11;
    private static final int QUERIES = 1500;
```

1. Tạo một đồ thị nhỏ ngẫu nhiên, 6 đỉnh và 11 cạnh.
2. Sinh 1.500 mẫu ngẫu nhiên.
3. Tính đáp án bằng cách **ngu nhưng chắc**: thử mọi cách gán đỉnh và cạnh.
4. So với bộ máy thật.

Đồ thị nhỏ vì cách ngu rất chậm. Nhỏ mà đủ lạ: cạnh nối với chính mình, hai cạnh song song, biến dùng lại hai lần. Khi sai, kiểm thử in ra `seed`. Chạy lại với đúng số đó thì gặp lại đúng lỗi đó.

## 13. Bài tập

1. Thêm phép `<` vào `HoiDap`. Phải sửa mấy chỗ?
2. Thêm phép chia và báo lỗi khi chia cho 0. Đặt kiểm tra ở bước dựng cây hay bước tính cây?
3. Viết `HoiDap` sao cho báo lỗi khi còn chữ thừa, ví dụ `2 + 3 4`.
4. Trên `hoc_tap`, chạy `PROFILE MATCH (a:người {tên: 'An'})-[:quen]->(b) RETURN b.tên`. Bước đầu tiên tên gì? Vì sao không phải là tìm bằng chỉ mục?
5. Câu `MATCH (a:người), (b:người) RETURN count(*)` trên 1.000 người tạo ra bao nhiêu dòng ở giữa? Máy khuyên gì khi bạn `EXPLAIN`?
6. Vì sao `ORDER BY a.tuổi LIMIT 10` tốn ít bộ nhớ hơn `ORDER BY a.tuổi`?

### Lời giải

1. Hai chỗ: `soSanh()` để đọc được, và `tinh()` để tính được. Nếu `<` là một **loại nút** mới thay vì một chuỗi trong `phep`, trình biên dịch sẽ nhắc bạn chỗ thứ hai. Đó là lý do dự án dùng `enum Binary` chứ không dùng chuỗi.
2. Bước tính cây. Lúc dựng cây chưa biết giá trị của biến.
3. Sau khi gọi `hoac()`, kiểm tra `at == tu.size()`. `CypherParser.parse` có đúng dòng kiểm tra đó: gặp từ khác `END` thì báo lỗi.
4. `NodeByIdSeek`. `tên` là khóa chính nên từ "An" tính ra ngay ID `1:An`, lấy thẳng, nhanh hơn mọi chỉ mục.
5. 1.000 × 1.000 = 1.000.000 dòng. Máy nhắc rằng các phần của mẫu không nối với nhau.
6. Có `LIMIT` thì chỉ cần giữ 10 dòng tốt nhất tới lúc này, dòng mới kém hơn cả 10 thì bỏ ngay.

## 14. Nhớ lại nhanh

- Chữ → từ → cây → kiểm tra nghĩa → kế hoạch → chạy.
- Thứ tự ưu tiên của phép tính nằm ở chỗ hàm nào gọi hàm nào.
- `null` là "không biết", và `WHERE` chỉ giữ dòng chắc chắn đúng.
- Kế hoạch được chọn bằng ước lượng. Ước lượng chỉ cần đủ để xếp hạng.
- Lọc càng sớm càng tốt, dừng càng sớm càng tốt.
- Đừng đoán vì sao chậm. `EXPLAIN` để xem, `PROFILE` để đo.

[Trang sau](08-phan-tan.md): một máy chủ hỏng thì sao? Ba máy cùng giữ một kho thế nào cho khỏi lệch nhau.

# Java cơ bản

Trang này đi qua 12 khái niệm nền của Java. Khái niệm nào cũng có ba phần: nói bằng lời thường, đoạn mã thật trong dự án, rồi việc để bạn tự làm. Ví dụ xuyên suốt là một việc rất nhỏ: **lưu lại rằng An quen Bình**.

Đường dẫn file trong bài tính từ `graph-server/src/main/java/vn/graphplatform/`. Trong VS Code, bấm **Ctrl+P** rồi gõ tên file là mở được.

| Khái niệm | Câu hỏi nó trả lời | File đọc kèm |
|---|---|---|
| Lớp, đối tượng | Dữ liệu và việc làm với dữ liệu đó để ở đâu? | `KnownGraphs.java` |
| Đóng gói | Làm sao để người khác không phá hỏng trạng thái bên trong? | `KnownGraphs.java` |
| Interface, đa hình | Làm sao gọi một việc mà không cần biết ai làm? | `GraphDetail.java` |
| Record | Làm sao chở vài giá trị đi cùng nhau cho gọn? | `Paging.java`, `EdgeId.java` |
| Enum | Làm sao chỉ cho phép vài giá trị cố định? | `Table.java`, `Direction.java` |
| Sealed interface | Làm sao để trình biên dịch nhắc khi xử lý thiếu trường hợp? | `Element.java` |
| Generics | Làm sao viết một lần, dùng cho nhiều kiểu? | `Page.java` |
| Collections | Chọn List, Set hay Map? | `ElementRows.java` |
| Lambda | Làm sao đưa "một việc" cho người khác làm hộ? | `GraphStore.java` |
| Stream | Làm sao lọc và đổi danh sách mà không viết vòng lặp? | `GraphController.java` |
| Optional | Làm sao nói rõ "có thể không có"? | `GraphCatalog.java` |
| Exception | Khi không làm được thì báo thế nào? | `DomainException.java` |

## 1. Lớp và đối tượng

**Nói đơn giản.** Lớp là bản vẽ, đối tượng là ngôi nhà xây theo bản vẽ đó. Bản vẽ nói ngôi nhà có gì (**trường**) và làm được gì (**phương thức**). Một bản vẽ xây được nhiều nhà, mỗi nhà có đồ đạc riêng.

Trong dự án, `KnownGraphs` là lớp giữ giùm thông tin các đồ thị trong bộ nhớ, để khỏi hỏi cơ sở dữ liệu mỗi lần. Đây là phần khung của nó:

```java
// catalog/application/KnownGraphs.java
final class KnownGraphs {
// …
private final Map<Long, Known> graphs = new ConcurrentHashMap<>();
private final AtomicLong generation = new AtomicLong();
// …
void forget() {
    generation.incrementAndGet();
}
```

Đọc từng phần:

- `final class`: không ai được viết lớp con kế thừa lớp này. Tác giả muốn chắc chắn cách hoạt động không bị sửa từ bên ngoài.
- `private final Map<Long, Known> graphs`: trường tên `graphs`. `private` là chỉ mã bên trong lớp thấy được. `final` là sau khi gán thì không trỏ sang `Map` khác được nữa, nhưng nội dung bên trong `Map` vẫn thêm bớt được.
- `void forget()`: phương thức. `void` nghĩa là làm xong không trả lại gì.

Nơi tạo ra đối tượng là lớp `GraphService`, chỉ bằng một chữ `new`:

```java
// catalog/application/GraphService.java
private final KnownGraphs known = new KnownGraphs();
```

**Hàm khởi tạo** (constructor) là đoạn chạy đúng một lần lúc `new`, để đối tượng vừa sinh ra đã dùng được ngay. Tên của nó trùng tên lớp và không có kiểu trả về:

```java
// store/engine/GraphStore.java
GraphStore(
        String name,
        TransactionDB db,
        Map<Table, ColumnFamilyHandle> tables,
        ColumnFamilyHandle marks,
        WriteOptions writing,
        ChangeLog log)
        throws RocksDBException {
    this.db = db;
    this.tables = tables;
    this.marks = marks;
    this.sessions = new StoreSessions(name, db, tables, marks, writing, log);
}
```

`this.db` là trường của đối tượng đang được tạo. Bên phải dấu `=` là thứ người gọi đưa vào.

> **Hay nhầm.** `final` không làm cho dữ liệu bất biến. `final List<String> ten` vẫn gọi `ten.add("An")` được. Muốn bất biến thật thì dùng `List.of(...)` hoặc `List.copyOf(...)`.

## 2. Đóng gói

**Nói đơn giản.** Máy ATM giữ tiền bên trong, bạn chỉ dùng được các nút. Không ai mở nắp ra tự lấy tiền, nên máy luôn biết chính xác còn bao nhiêu.

`KnownGraphs` có một `Map` bên trong, và cách cập nhật nó khá tinh tế (trang 2 sẽ mổ xẻ). Nếu để người khác tự thêm bớt vào `Map` này thì chỉ một chỗ quên quy tắc là cả hệ thống trả dữ liệu cũ. Vì vậy bên ngoài chỉ có bốn nút bấm:

| Phương thức | Bên ngoài hiểu là |
|---|---|
| `find(id, load)` | Cho tôi đồ thị này. Chưa nhớ thì dùng `load` để đọc |
| `changing(id)` | Tôi sắp đổi đồ thị này |
| `changed(id)` | Tôi đổi xong rồi |
| `forget()` | Quên hết đi |

Java có bốn mức cho xem:

| Viết | Ai thấy được | Ví dụ trong dự án |
|---|---|---|
| `private` | Chỉ trong lớp | `KnownGraphs.graphs` |
| không viết gì | Các lớp cùng thư mục (cùng package) | `class GraphController`: miền khác không gọi được |
| `protected` | Cùng package và lớp con | Hàm khởi tạo của `DomainException` |
| `public` | Mọi nơi | `interface GraphCatalog` |

Để ý `class GraphController` **không có** chữ `public`. Đây là lựa chọn có chủ ý: chỉ Spring cần tới nó, các miền khác không có lý do gọi thẳng. Càng ít thứ `public` thì càng dễ sửa về sau, vì bạn biết chắc ai đang dùng.

## 3. Interface và đa hình

**Nói đơn giản.** Ổ cắm điện là một hợp đồng: thiết bị nào có phích đúng chuẩn thì cắm vào chạy, dù là quạt hay đèn. Ổ cắm không cần biết tên thiết bị. **Interface** là hợp đồng đó. **Đa hình** là việc nhiều thiết bị khác nhau cùng cắm được vào một ổ.

Trang danh sách đồ thị hiện tên, số đỉnh, số cạnh và hình vẽ nhỏ của cấu trúc. Tên nằm ở miền `catalog`, số đỉnh do miền `graphdata` đếm, hình vẽ do miền `schema` dựng. `catalog` nằm dưới hai miền kia nên không được gọi ngược lên. Cách giải quyết là một interface chỉ có một phương thức:

```java
// catalog/api/GraphDetail.java
/** Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách. */
public interface GraphDetail {
    void describe(Graph graph, Map<String, Object> detail);
}
```

Hai miền ở trên mỗi miền viết một lớp thực hiện hợp đồng đó. Lớp thứ nhất thêm hình vẽ cấu trúc:

```java
// schema/web/SchemaScriptController.java
public void describe(Graph graph, Map<String, Object> detail) {
    detail.put("schemaview", picture(schemas.seen(graph)));
}
```

Lớp thứ hai là `GraphStatistics`, thêm các con số đếm được. Còn `GraphController` chỉ cầm một danh sách và gọi từng cái:

```java
// catalog/web/GraphController.java
details.forEach(detail -> detail.describe(graph, view));
```

Dòng này không hề nhắc tới `GraphStatistics` hay `SchemaScriptController`. Mai có miền thứ ba muốn thêm thông tin thì viết thêm một lớp, `GraphController` không phải sửa chữ nào.

**Tách interface cho nhỏ.** `GraphService` làm rất nhiều việc, nhưng không ai phải nhìn thấy hết:

```java
// catalog/application/GraphService.java
public class GraphService implements GraphCatalog, GraphLifecycle, GraphSettings, GraphStoreAccess, GraphVersion {
```

Miền `query` chỉ cần tra tên đồ thị nên chỉ nhận `GraphCatalog`. Miền `operations` cần khôi phục bản sao lưu nên nhận thêm `GraphLifecycle`. Người nhận `GraphCatalog` không thể lỡ tay xóa đồ thị, vì trong tay họ không có nút đó.

> **Tự làm.** Mở `GraphDetail.java`, bấm chuột phải vào tên `GraphDetail`, chọn **Find All Implementations**. Bạn phải thấy đúng hai lớp vừa nói.

## 4. Record

**Nói đơn giản.** Record là phong bì trong suốt: bỏ vài thứ vào, dán lại, ai cũng đọc được nhưng không ai sửa được. Bạn chỉ khai báo bên trong có gì, Java tự viết hàm khởi tạo, hàm đọc, `equals`, `hashCode` và `toString`.

Mã của một cạnh cần năm thông tin mới phân biệt được với mọi cạnh khác:

```java
// graphdata/model/EdgeId.java
public record EdgeId(Object source, long parent, long label, List<Object> sortKeys, Object target) {
```

Muốn lấy đỉnh nguồn thì gọi `id.source()`. Hai `EdgeId` có năm phần giống hệt nhau thì `equals` trả về `true`, dù là hai đối tượng khác nhau trong bộ nhớ.

**Kiểm tra ngay lúc tạo.** Record cho viết một đoạn chạy trước khi các trường được gán. `Paging` là "trang mấy, mỗi trang bao nhiêu dòng". Người dùng có thể để trống, nên nó tự điền:

```java
// shared/paging/Paging.java
public record Paging(Integer page, Integer size) {
    public Paging {
        page = page == null || page < 1 ? 1 : page;
        size = size == null || size == 0 ? 10 : size;
    }

    public boolean all() {
        return size < 0;
    }
```

Nhờ vậy, ở mọi chỗ khác không còn ai phải hỏi "`page` có `null` không". Đối tượng đã tạo được thì chắc chắn hợp lệ.

**Đổi một trường của thứ không đổi được.** `Graph` là record nên không có `setNickname`. Muốn đổi tên thì tạo bản mới, chép các trường còn lại:

```java
// catalog/model/Graph.java
public Graph withStore(String store) {
    return new Graph(
            id, space, name, nickname, store, version + 1, isDefault, readOlap, changes, creator, createdAt);
}
```

Để ý `version + 1`: đổi kho thì phiên bản phải tăng, và quy tắc đó nằm ngay trong phương thức này nên không ai quên được.

Tự gõ chương trình sau để thấy khác biệt giữa lớp thường và record:

```java
// Tự gõ: SoSanh.java
public class SoSanh {
    static class CanhThuong {
        final String tu;
        final String den;

        CanhThuong(String tu, String den) {
            this.tu = tu;
            this.den = den;
        }
    }

    record Canh(String tu, String den) {
    }

    public static void main(String[] args) {
        System.out.println(new CanhThuong("An", "Bình").equals(new CanhThuong("An", "Bình")));
        System.out.println(new Canh("An", "Bình").equals(new Canh("An", "Bình")));
        System.out.println(new Canh("An", "Bình"));
    }
}
```

Chạy bằng `java SoSanh.java`:

```text
false
true
Canh[tu=An, den=Bình]
```

Dòng đầu là `false` vì lớp thường chỉ coi hai biến là bằng nhau khi chúng trỏ vào **cùng một đối tượng**.

> **Hay nhầm.** Record chứa mảng thì `equals` lại so địa chỉ của mảng, không so nội dung. Mục 8 có một ví dụ thật trong dự án và cách tránh.

## 5. Enum

**Nói đơn giản.** Đèn giao thông chỉ có đỏ, vàng, xanh. Nếu lưu màu bằng chữ thì sớm muộn có người gõ "xnah". Enum liệt kê sẵn các giá trị được phép, gõ sai là không biên dịch được.

Chiều của cạnh chỉ có ba khả năng, và enum còn mang theo cả hành vi:

```java
// graphdata/model/Direction.java
OUT,
IN,
BOTH;

/** Chiều khi nhìn từ đầu kia. */
public Direction opposite() {
    return switch (this) {
        case OUT -> IN;
        case IN -> OUT;
        case BOTH -> BOTH;
    };
}
```

`switch` ở đây là một **biểu thức**: nó trả về giá trị. Vì đã đủ cả ba trường hợp nên không cần `default`. Mai thêm giá trị thứ tư vào enum mà quên sửa chỗ này thì chương trình không biên dịch được, đó là điều ta muốn.

`Table` là enum liệt kê chín bảng của kho dữ liệu. Mỗi giá trị kèm một dòng chú thích nói khóa là gì, giá trị là gì, nên bản thân enum cũng là tài liệu:

```java
// store/model/Table.java
/** Đỉnh nguồn, nhãn, khóa sắp xếp, đỉnh đích → nội dung cạnh. */
OUT,
/** Như OUT nhưng nhìn từ đỉnh đích, để đi ngược chiều cạnh cũng nhanh như đi xuôi. */
IN,
```

## 6. Sealed interface và so khớp kiểu

**Nói đơn giản.** Một phần tử của đồ thị hoặc là đỉnh, hoặc là cạnh, không có loại thứ ba. `sealed` nói đúng điều đó với trình biên dịch:

```java
// graphdata/model/Element.java
public sealed interface Element permits Vertex, Edge {
    Object id();

    /** Tên loại. */
    String label();
```

`permits Vertex, Edge` nghĩa là chỉ hai kiểu này được phép là `Element`. Nhờ biết chắc danh sách, `switch` có thể tách theo kiểu mà không cần `default`:

```java
// graphdata/storage/ElementCodec.java
/** Khóa ở bảng chính: VERTEX với đỉnh, OUT với cạnh. */
static byte[] key(Element element) {
    return switch (element) {
        case Vertex vertex -> vertexKey(vertex.id());
        case Edge edge -> outKey(edge.id());
    };
}
```

`case Vertex vertex` làm hai việc một lúc: hỏi "có phải `Vertex` không", và nếu đúng thì đặt luôn vào biến `vertex` đã đúng kiểu. Kiểu viết cũ phải hỏi `instanceof` rồi ép kiểu bằng tay.

Trong dự án, cách này được dùng nhiều nhất ở bộ đọc câu lệnh Cypher: `Clause` (một mệnh đề) và `Expr` (một biểu thức) đều là `sealed`. Bạn sẽ gặp lại ở trang 7.

> **Khi nào dùng cái nào?** Danh sách kiểu **cố định** và bạn hay thêm việc làm mới: dùng `sealed` với `switch`. Việc làm cố định và bạn hay thêm **kiểu** mới: dùng interface thường như `GraphDetail`.

## 7. Generics

**Nói đơn giản.** Cái hộp ghi nhãn "đựng táo" thì mở ra chắc chắn là táo. Generics là cái nhãn đó: `List<String>` chỉ chứa chữ, bỏ số vào thì không biên dịch được.

Rất nhiều màn hình cần chia trang: danh sách đồ thị, tài khoản, tác vụ. Thay vì viết `GraphPage`, `UserPage`, `TaskPage`, dự án có một record dùng chung:

```java
// shared/paging/Page.java
public record Page<T>(List<T> records, long total, long current, long size, long pages) {
    public static <T> Page<T> of(List<T> records, long total, Paging paging) {
        long size = paging.all() ? total : paging.size();
        return new Page<>(
                records, total, paging.all() ? 1 : paging.page(), size, size == 0 ? 0 : (total + size - 1) / size);
    }
// …
public <R> Page<R> map(Function<? super T, ? extends R> change) {
    return new Page<>(records.stream().<R>map(change).toList(), total, current, size, pages);
}
```

- `<T>` là chỗ trống cho kiểu, người dùng điền sau: `Page<Graph>`, `Page<Task>`.
- `<R>` trong `map` là chỗ trống thứ hai: đổi trang chứa `T` thành trang chứa `R`.
- `Function<? super T, ? extends R>` trông đáng sợ nhưng ý rất đời thường. Hàm nhận vào được `T` **hoặc thứ rộng hơn** `T` (`? super T`). Hàm trả về `R` **hoặc thứ hẹp hơn** `R` (`? extends R`). Nhờ vậy, một hàm viết cho `Object` cũng dùng được với trang chứa `Graph`.

Cách nhớ, trong sách hay gọi là **PECS**: thứ để **lấy ra** thì `extends`, thứ để **bỏ vào** thì `super`.

> **Hay nhầm.** `List<Vertex>` không phải là một loại `List<Element>`, dù `Vertex` là một loại `Element`. Nếu được phép thì có người sẽ bỏ `Edge` vào danh sách `Vertex`. Muốn nhận cả hai thì viết `List<? extends Element>`.

## 8. Collections: chọn đúng hộp đựng

**Nói đơn giản.** Có ba câu hỏi cần trả lời trước khi chọn:

1. Tra theo khóa hay chỉ đi qua lần lượt? Tra theo khóa thì `Map`.
2. Có được trùng không? Không được trùng thì `Set`.
3. Thứ tự có quan trọng không? Không quan trọng: `Hash…`. Theo lúc thêm vào: `Linked…`. Theo giá trị: `Tree…`.

Dự án dùng gần như đủ bộ, mỗi chỗ có lý do:

| Kiểu | Dùng ở đâu | Vì sao chọn nó |
|---|---|---|
| `ArrayList` | `EdgeId.parse` gom khóa sắp xếp | Chỉ thêm vào cuối rồi đọc lại |
| `LinkedHashMap` | `GraphController.view` | Trả JSON ra đúng thứ tự đã ghi, người đọc dễ theo |
| `LinkedHashSet` | `WordTokenizer.of` tách từ | Bỏ từ trùng nhưng giữ thứ tự trong câu |
| `TreeMap` | `ElementRows.of` | Các dòng phải xếp theo khóa |
| `ConcurrentHashMap` | `KnownGraphs` | Nhiều luồng đọc ghi cùng lúc |
| `WeakHashMap` | `GraphStatistics` | Kho bị đóng thì số đếm cũ tự biến mất |
| `LinkedBlockingQueue` | `WriteBehind` | Bên này thêm, bên kia lấy, hết chỗ thì biết ngay |

**Ví dụ thật: một cạnh thành những dòng nào?** Khi lưu "An quen Bình", `ElementRows` trả về danh sách dòng cần ghi:

```java
// graphdata/storage/ElementRows.java
public record Row(Table table, byte[] key) implements Comparable<Row> {
    @Override
    public int compareTo(Row other) {
        int tables = table.compareTo(other.table);
        return tables != 0 ? tables : Arrays.compareUnsigned(key, other.key);
    }
}
// …
public static SortedMap<Row, byte[]> of(Schema schema, StoredElement stored) {
    SortedMap<Row, byte[]> rows = new TreeMap<>();
    byte[] content = ElementCodec.content(schema, stored);
    switch (stored.element()) {
        case Vertex vertex -> rows.put(new Row(Table.VERTEX, ElementCodec.vertexKey(vertex.id())), content);
        case Edge edge -> {
            rows.put(new Row(Table.OUT, ElementCodec.outKey(edge.id())), content);
            rows.put(new Row(Table.IN, ElementCodec.inKey(edge.id())), content);
        }
    }
    rows.put(new Row(Table.LABEL, ElementCodec.labelKey(stored)), EMPTY);
```

Đọc kỹ `Row`: nó là record có một trường kiểu `byte[]`, đúng cái bẫy ở mục 4. Nếu bỏ `Row` vào `HashMap` thì hai dòng cùng khóa vẫn bị coi là khác nhau. Dự án dùng `TreeMap`, và `TreeMap` so bằng `compareTo` chứ không dùng `equals`. Hàm `compareTo` ở đây gọi `Arrays.compareUnsigned` để so **nội dung** mảng.

Tự kiểm chứng:

```java
// Tự gõ: KhoaLaMang.java
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class KhoaLaMang {
    record Dong(String bang, byte[] khoa) implements Comparable<Dong> {
        @Override
        public int compareTo(Dong kia) {
            int b = bang.compareTo(kia.bang);
            return b != 0 ? b : Arrays.compareUnsigned(khoa, kia.khoa);
        }
    }

    static int dem(Map<Dong, String> map) {
        map.put(new Dong("OUT", new byte[] {1, 2}), "lần một");
        map.put(new Dong("OUT", new byte[] {1, 2}), "lần hai");
        return map.size();
    }

    public static void main(String[] args) {
        System.out.println("HashMap giữ " + dem(new HashMap<>()) + " dòng");
        System.out.println("TreeMap giữ " + dem(new TreeMap<>()) + " dòng");
    }
}
```

```text
HashMap giữ 2 dòng
TreeMap giữ 1 dòng
```

## 9. Lambda: đưa một việc cho người khác làm

**Nói đơn giản.** Bạn gửi xe ở bãi: bạn chỉ nói "rửa xe giúp tôi", còn mở cổng, tìm chỗ, đóng cổng là việc của bãi. Lambda là câu "rửa xe giúp tôi": một đoạn việc được đưa đi như một giá trị.

Ghi vào kho phải mở giao dịch, làm, chốt, đụng nhau thì làm lại, cuối cùng đóng. Phần duy nhất thay đổi là "làm". Vậy nên phần đó là tham số:

```java
// store/engine/GraphStore.java
public <T> T write(Function<StoreTransaction, T> work) {
    return using(() -> holding(writers.readLock(), () -> sessions.write(work)));
}

// store/session/StoreSessions.java
public <T> T write(Function<StoreTransaction, T> work) {
    for (int attempt = 1; ; attempt++) {
        try (StoreTransaction tx = new StoreTransaction(target)) {
            T result = work.apply(tx);
            tx.commit();
            return result;
        } catch (ConflictException e) {
            if (attempt == ATTEMPTS) {
                throw e;
            }
            pause(attempt);
        }
    }
}
```

`Function<StoreTransaction, T>` đọc là: một việc nhận vào giao dịch và trả về kết quả kiểu `T`. Chỗ gọi chỉ còn đúng việc của mình:

```java
// graphdata/session/GraphSessions.java
if (!many) {
    return write(graph, editor -> editor.removeVertex(id));
}
```

Bốn kiểu có sẵn hay gặp nhất:

| Kiểu | Nhận | Trả | Ví dụ trong dự án |
|---|---|---|---|
| `Function<A, B>` | A | B | `write(work)` ở trên |
| `Supplier<A>` | không | A | `KnownGraphs.find(id, load)`: chưa nhớ thì mới gọi `load` |
| `Consumer<A>` | A | không | `WriteBehind` nhận cách ghi một lô |
| `Predicate<A>` | A | đúng/sai | `WriteBehind.forget(unwanted)` |

**Vì sao `find` nhận `Supplier` chứ không nhận luôn đồ thị?** Nếu viết `known.find(id, graphs.findById(id))` thì cơ sở dữ liệu bị hỏi **trước** khi `find` chạy, và việc ghi nhớ thành vô nghĩa. Đưa vào `() -> graphs.findById(id)` thì chỉ lúc cần mới hỏi.

> **Hay nhầm.** Lambda chỉ dùng được biến bên ngoài khi biến đó không đổi sau khi gán. Vì vậy trong `GraphSessions.batches` có dòng `byte[] start = at;` trông như thừa: `at` thay đổi theo vòng lặp nên phải chép ra một biến không đổi.

## 10. Stream: dây chuyền xử lý danh sách

**Nói đơn giản.** Hãy hình dung băng chuyền: nguyên liệu vào, qua khâu lọc, qua khâu đổi, cuối cùng đóng hộp. Mỗi khâu làm một việc.

Lọc những đồ thị mà người đang đăng nhập được xem:

```java
// catalog/application/GraphService.java
public List<Graph> list(String space) {
    SpaceAccess access = permissions.in(space);
    return graphs.findBySpaceOrderByName(space).stream()
            .filter(graph -> access.on(graph.name()).any())
            .toList();
}
```

Đọc từ trái sang: lấy các đồ thị trong không gian, giữ những cái có ít nhất một quyền, gom thành danh sách.

Các khâu hay dùng, kèm chỗ có thật:

| Khâu | Việc | Ở đâu |
|---|---|---|
| `filter` | Giữ lại những thứ thỏa điều kiện | `GraphService.list` |
| `map` | Đổi từng thứ sang thứ khác | `Page.map` |
| `flatMap` | Mỗi thứ nở ra nhiều thứ rồi dồn chung một hàng | `IndexPlanner`: mỗi chỉ mục cho ra vài cách tìm |
| `skip`, `limit` | Bỏ qua, rồi lấy tối đa | `Page.cut` |
| `sum`, `count` | Ra một con số | `GraphStatistics.Counts.vertexCount` |
| `collect(toMap)` | Gom thành `Map` | `GraphService.spaceNames` |

**Hai điều phải nhớ.** Thứ nhất, các khâu ở giữa **chưa chạy** cho tới khi gặp khâu cuối (`toList`, `count`…). Thứ hai, `toList()` trả về danh sách không sửa được.

> **Khi nào đừng dùng Stream?** Khi phải dừng giữa chừng theo nhiều điều kiện, hoặc khi vòng lặp chạy hàng triệu lần trong thuật toán. Trong `algorithm/olap` hầu hết là vòng `for` trên mảng số: nhanh hơn và dễ đoán hơn.

## 11. Optional: nói rõ "có thể không có"

**Nói đơn giản.** `null` là hộp thư trống mà không ai báo trước, thò tay vào mới biết. `Optional` là hộp có dán nhãn "có thể trống", nên ai mở cũng nhớ kiểm tra.

`GraphCatalog` có hai cách hỏi một đồ thị, và sự khác nhau nằm ngay ở kiểu trả về:

```java
// catalog/api/GraphCatalog.java
Graph get(String space, String name);

/** Bản mới nhất của đồ thị, hoặc rỗng nếu vừa bị xóa. */
Optional<Graph> find(long id);
```

- `get`: tên do người dùng gõ. Không có thì đó là **lỗi** phải báo cho họ.
- `find`: mã lấy từ trong hệ thống. Đồ thị có thể vừa bị xóa, đó là chuyện **bình thường**, người gọi tự quyết định làm gì.

Và cách đổi cái này thành cái kia:

```java
// catalog/application/GraphService.java
public Graph get(String space, String name) {
    return graphs.findBySpaceAndName(space, name).orElseThrow(() -> missing("Không có đồ thị '%s'", name));
}
```

> **Hay nhầm.** Đừng gọi `.get()` trên `Optional` khi chưa kiểm tra, như vậy chẳng khác gì dùng `null`. Dùng `orElse`, `orElseThrow`, `ifPresent` hoặc `map`. Và chỉ dùng `Optional` làm kiểu **trả về**, đừng dùng làm trường hay tham số.

## 12. Exception: báo lỗi cho tử tế

**Nói đơn giản.** Có hai loại hỏng. Loại một là **người dùng làm sai**: gõ tên trùng, thiếu quyền. Họ cần một câu dễ hiểu. Loại hai là **hệ thống hỏng**: đĩa đầy, mất mạng. Người vận hành cần chi tiết kỹ thuật.

Dự án dùng một lớp cho loại một. Câu trong lớp này được trả **nguyên văn** cho người dùng:

```java
// shared/error/DomainException.java
public class DomainException extends RuntimeException implements CodedError {
    private final ErrorCode code;

    protected DomainException(ErrorCode code, String message) {
        super(message);
// …
public static DomainException missing(String message, Object... args) {
    return new DomainException(ErrorCode.NOT_FOUND, message.formatted(args));
}
// …
public static void check(boolean ok, String message, Object... args) {
    if (!ok) {
        throw bad(message, args);
    }
}
```

`missing(...)`, `conflict(...)`, `forbidden(...)` là các **phương thức tạo sẵn**: tên của chúng nói rõ loại lỗi hơn là viết `new DomainException(ErrorCode.NOT_FOUND, …)`. Nhờ vậy chỗ dùng đọc như câu nói:

```java
// catalog/application/GraphService.java
if (spaces.findByName(space).isEmpty()) {
    throw missing("Không có không gian '%s'", space);
}
```

Mỗi loại lỗi được đổi thành một mã HTTP ở đúng một chỗ, là `ApiErrors.java`. Trang 3 sẽ nói tiếp.

**Đóng đồ mượn: `try-with-resources`.** Giao dịch, file, kết nối là đồ mượn, mượn thì phải trả kể cả khi có lỗi. Khai báo trong ngoặc sau `try` thì Java tự gọi `close()`:

```java
// store/session/StoreSessions.java
try (SnapshotReader reader = new SnapshotReader(target.db(), target.tables())) {
    return work.apply(reader);
}
```

**Giữ lại nguyên nhân gốc.** Khi đổi một lỗi kỹ thuật thành lỗi của mình, luôn đưa lỗi cũ vào làm tham số cuối. Thiếu nó thì lúc điều tra không còn dấu vết:

```java
// store/engine/GraphStore.java
throw new StoreException("Không chép được dữ liệu sang " + folder, e);
```

**Chuyện thú vị: exception không có dấu vết.** `GraphSessions` có một lỗi riêng tên `Outdated`, chỉ để nói "schema vừa đổi, làm lại đi". Nó không bao giờ tới tay ai, nên tác giả tắt luôn việc ghi lại đường gọi hàm, là phần tốn nhất khi tạo một exception:

```java
// graphdata/session/GraphSessions.java
private static final class Outdated extends RuntimeException {
    Outdated() {
        super(null, null, false, false);
    }
}
```

## 13. Chữ tiếng Việt và byte

Đây là chỗ người Việt lập trình hay vấp nhất. Chữ "ễ" có thể được lưu bằng **một** ký tự hoặc **ba** ký tự ghép lại (e, dấu mũ, dấu ngã). Nhìn giống hệt nhau nhưng máy coi là khác.

```java
// Tự gõ: ChuCoDau.java
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

public class ChuCoDau {
    public static void main(String[] args) {
        String lien = Normalizer.normalize("Nguyễn", Normalizer.Form.NFC);
        String roi = Normalizer.normalize("Nguyễn", Normalizer.Form.NFD);
        System.out.println(lien.equals(roi));
        System.out.println(lien.length() + " và " + roi.length() + " ký tự");
        System.out.println(lien.getBytes(StandardCharsets.UTF_8).length + " byte");
        System.out.println(lien.equals(Normalizer.normalize(roi, Normalizer.Form.NFC)));
    }
}
```

```text
false
6 và 8 ký tự
8 byte
true
```

Vì vậy `WordTokenizer.java` luôn đưa chữ về một cách viết trước khi tách từ:

```java
// shared/text/WordTokenizer.java
// Cùng chữ "ễ" có thể là một ký tự hoặc ba ký tự ghép lại, nên đưa về một cách viết trước.
String composed = Normalizer.normalize(text, Normalizer.Form.NFC);
```

Dòng thứ ba của kết quả cũng đáng nhớ: 6 ký tự nhưng 8 byte. Đổi chữ thành byte thì **luôn ghi rõ** `StandardCharsets.UTF_8`.

Còn làm sao để byte của số âm đứng trước byte của số dương? Câu đó rất hay, và là linh hồn của kho dữ liệu. Mời bạn sang trang 5.

## 14. Bài tập

Làm lần lượt. Bài nào cũng dùng file có thật.

1. **Đọc.** Mở `Paging.java`. Người dùng gửi `page = 0, size = 0` thì `offset()` ra bao nhiêu? Gửi `page = 3, size = 20` thì sao?
2. **Đoán lỗi.** Trong `Direction.java`, bạn thêm giá trị `NONE` vào enum mà không sửa gì khác. Chuyện gì xảy ra lúc biên dịch?
3. **Viết.** Viết record `KhoangTuoi(Integer tu, Integer den)`: để trống `tu` thì coi là 0, để trống `den` thì coi là 150, `tu` lớn hơn `den` thì báo lỗi. Thêm phương thức `boolean chua(int tuoi)`.
4. **Sửa.** Đoạn sau có hai chỗ dở, hãy chỉ ra: `Optional<Graph> g = catalog.find(id); return g.get().name();`
5. **Thiết kế.** Bạn muốn danh sách đồ thị hiện thêm "lần sao lưu gần nhất". Miền `operations` biết thông tin này. Bạn viết gì, ở đâu, và có phải sửa `GraphController` không?

### Lời giải

1. `page = 0` nhỏ hơn 1 nên thành 1, `size = 0` thành 10, `offset()` là 0. Với `page = 3, size = 20` thì `(3 - 1) × 20 = 40`.
2. Không biên dịch được. `switch` trong `opposite()` là biểu thức và không có `default`, nên phải đủ mọi giá trị. Trình biên dịch chỉ đúng dòng cần sửa.
3. Một cách viết:

```java
// Tự gõ: TuoiThu.java
public class TuoiThu {
    record KhoangTuoi(Integer tu, Integer den) {
        KhoangTuoi {
            tu = tu == null ? 0 : tu;
            den = den == null ? 150 : den;
            if (tu > den) throw new IllegalArgumentException("Từ " + tu + " lớn hơn đến " + den);
        }

        boolean chua(int tuoi) {
            return tuoi >= tu && tuoi <= den;
        }
    }

    public static void main(String[] args) {
        System.out.println(new KhoangTuoi(18, null).chua(25));
        System.out.println(new KhoangTuoi(null, 17).chua(25));
        try {
            new KhoangTuoi(30, 20);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

```text
true
false
Từ 30 lớn hơn đến 20
```

4. Gọi `.get()` khi chưa biết có hay không, và nếu không có thì người dùng nhận một lỗi kỹ thuật khó hiểu. Nên viết `catalog.find(id).orElseThrow(() -> missing("Đồ thị này vừa bị xóa")).name()`.
5. Viết trong miền `operations` một lớp có `@Component` và `implements GraphDetail`, trong `describe` thì thêm `detail.put("last_backup", …)`. Không phải sửa `GraphController`: Spring tự đưa lớp mới vào danh sách. Trang 3 giải thích vì sao.

## 15. Nhớ lại nhanh

- Trường để `private`, mở ra bên ngoài càng ít càng tốt.
- Chở dữ liệu thì dùng record. Tập giá trị cố định thì dùng enum. Tập kiểu cố định thì dùng `sealed`.
- Có thể không có thì trả `Optional`. Sai thì ném exception có câu dễ hiểu.
- Mượn tài nguyên thì `try (…)`.
- Chữ tiếng Việt: chuẩn hóa NFC và ghi rõ UTF-8.

[Trang sau](02-java-nang-cao.md): điều gì xảy ra khi **hai người cùng lúc** làm những việc trên.

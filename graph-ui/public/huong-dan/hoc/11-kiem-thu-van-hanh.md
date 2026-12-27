# Trang 11. Kiểm thử, đóng gói, vận hành

Mười trang trước cho bạn thấy "An quen Bình" được ghi, tìm, chia sẻ, bảo vệ ra sao. Trang cuối trả lời câu khó chịu nhất:

> Làm sao biết nó **đúng**? Và tháng sau, khi bạn sửa một chỗ khác, làm sao biết nó **vẫn đúng**?

```text
sửa mã ─> biên dịch, cảnh báo cũng là lỗi ─> kiểm thử ─> luật kiến trúc ─> soát lỗi tự động ─> đo độ phủ
                                                                                                  │
      theo dõi <── chạy thật <── đóng gói thành một file <────────────────────────────────────────┘
```

Mỗi mũi tên là một **cửa**. Hỏng ở cửa nào thì dừng ở cửa đó. Càng về sau, sửa càng đắt.

| Khái niệm | Ở đâu trong dự án |
|---|---|
| Dựng dự án | `graph-server/pom.xml` |
| Kiểm thử đơn vị | `store/bytes/BytesTest` |
| Kiểm thử cả ứng dụng | `AppTest`, `ApiTest` |
| Kiểm thử bằng số ngẫu nhiên | `query/cypher/RandomPatternTest`, `graphdata/RandomOperationsTest` |
| Dựng cảnh trớ trêu | `Trouble`, `RestartTest` |
| Kiểm thử kiến trúc | `ModuleTest` |
| Độ phủ, soát lỗi, danh sách thư viện | JaCoCo, SpotBugs, CycloneDX trong `pom.xml` |
| Đo tốc độ | `SpeedCheck`, `RequestCostTest` |
| Theo dõi khi chạy | `operations/monitor/application`: `MetricsRecorder`, `MonitorService` |
| Đóng gói | `Dockerfile`, `compose.yaml`, `.github/workflows/ci.yml` |

## 1. Maven: người thợ dựng nhà theo bản vẽ

**Nói đơn giản.** Bạn không tự đi mua từng viên gạch. Bạn đưa bản vẽ, thợ biết phải mua gì, xây gì trước, gì sau. Bản vẽ là `pom.xml`.

Maven chạy theo các **giai đoạn** nối nhau. Gọi giai đoạn nào thì mọi giai đoạn trước nó cũng chạy:

| Lệnh | Làm thêm gì |
|---|---|
| `mvn compile` | Biên dịch mã chính |
| `mvn test` | Biên dịch và chạy kiểm thử |
| `mvn package` | Gói thành một file `.jar` |
| `mvn verify` | Đo độ phủ, soát lỗi. Đây là lệnh phải xanh trước khi coi là xong |

Hai cái cửa đầu tiên trong `pom.xml`:

```xml
# graph-server/pom.xml
<requireJavaVersion>
  <version>[${java.version},)</version>
  <message>Cần JDK ${java.version} trở lên. Đặt JAVA_HOME trỏ tới JDK đó rồi chạy lại.</message>
</requireJavaVersion>
# …
<!-- Mọi cảnh báo đều là lỗi, trừ serial vì không lớp nào ở đây được ghi ra bằng cách của Java. -->
<compilerArgs>
  <arg>-Xlint:all,-serial,-processing,-classfile,-path</arg>
  <arg>-Werror</arg>
</compilerArgs>
```

- Dùng nhầm bản Java thì dừng ngay với một câu nói rõ phải làm gì. Không có nó, bạn sẽ gặp một lỗi biên dịch khó hiểu ở một file chẳng liên quan.
- `-Werror`: **cảnh báo cũng là lỗi**. Dự án cho phép "vài cảnh báo thôi" thì một năm sau có tám trăm cái, và cái quan trọng nằm lẫn trong đó.

> **Tự làm.** Chạy một lớp kiểm thử của dự án, mở PowerShell:
>
> ```powershell
> $env:JAVA_HOME = "<thư mục JDK 25 của bạn>"
> cd graph-server
> mvn test "-Dtest=BytesTest"
> ```
>
> Dấu ngoặc kép quanh `-Dtest=…` là cần thiết trong PowerShell. Lần đầu Maven phải tải thư viện nên lâu, các lần sau nhanh hơn nhiều.

## 2. Một bài kiểm thử gồm ba phần

**Nói đơn giản.** Thử một cái công tắc: đèn đang tắt (**chuẩn bị**), bấm (**làm**), nhìn xem đèn có sáng không (**kiểm**). Tên nghề là Arrange, Act, Assert.

Bài kiểm thử nhỏ nhất và có lẽ quan trọng nhất của cả dự án:

```java
// store/bytes/BytesTest.java
void shorterTextComesFirstEvenInTheMiddleOfAKey() {
    byte[] a = new ByteWriter().value("a").value(9).bytes();
    byte[] ab = new ByteWriter().value("ab").value(1).bytes();
    assertThat(Arrays.compareUnsigned(a, ab)).isNegative();
}
```

Hai dòng chuẩn bị và làm, một dòng kiểm. Trang 5 đã nói vì sao thứ tự byte quyết định mọi thứ: bài này đỏ thì đồ thị không tìm nổi cạnh của An nữa.

Tự viết một JUnit tí hon để thấy bên trong không có phép thuật, chỉ là annotation và reflection ở trang 2:

```java
// Tự gõ: KiemThuTiHon.java
import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

public class KiemThuTiHon {
    @Retention(RetentionPolicy.RUNTIME)
    @interface BaiThu {
        String value();
    }

    static class DanhBaTest {
        final Map<String, String> quen = new HashMap<>();

        @BaiThu("Thêm rồi thì tìm thấy")
        void them() {
            quen.put("An", "Bình");
            bang("Bình", quen.get("An"));
        }

        @BaiThu("Danh bạ mới thì trống")
        void trong() {
            bang(0, quen.size());
        }

        @BaiThu("Bài này cố ý sai")
        void sai() {
            quen.put("An", "Bình");
            bang("Chi", quen.get("An"));
        }
    }

    static void bang(Object mong, Object that) {
        if (!Objects.equals(mong, that)) throw new AssertionError("mong " + mong + " mà được " + that);
    }

    public static void main(String[] args) throws Exception {
        Method[] bai = DanhBaTest.class.getDeclaredMethods();
        Arrays.sort(bai, Comparator.comparing(Method::getName));
        for (Method m : bai) {
            BaiThu ten = m.getAnnotation(BaiThu.class);
            if (ten == null) continue;
            Object moi = DanhBaTest.class.getDeclaredConstructor().newInstance(); // mỗi bài một đối tượng mới
            try {
                m.invoke(moi);
                System.out.println("đạt   " + ten.value());
            } catch (InvocationTargetException e) {
                System.out.println("hỏng  " + ten.value() + ": " + e.getCause().getMessage());
            }
        }
    }
}
```

Kết quả:

```text
hỏng  Bài này cố ý sai: mong Chi mà được Bình
đạt   Thêm rồi thì tìm thấy
đạt   Danh bạ mới thì trống
```

Hai điều JUnit thật cũng làm y như vậy:

- **Mỗi bài một đối tượng mới.** Bài "Thêm" để lại "Bình" trong danh bạ, mà bài "Danh bạ mới thì trống" vẫn đạt. Bài nào cũng phải tự đứng được một mình, chạy theo thứ tự nào cũng đúng.
- **Một bài hỏng không làm dừng các bài khác.** Bạn muốn biết hỏng một chỗ hay hỏng cả hệ thống.

### Đặt tên bài như viết yêu cầu

```text
CHU-14, AUT-12: hai người cùng lúc sửa một tài khoản thì không ai ghi đè mất phần của người kia
ELE-11: thêm, bỏ chỉ mục và thuộc tính trong lúc đang ghi thì không sót và không thừa dòng nào
AI-3: máy tắt giữa lúc ghi đồ thị và lưu việc duyệt, thì duyệt lại không sinh ra đỉnh trùng
```

`CHU-14`, `ELE-11` là mã của **quy tắc** trong `docs/DAC-TA.md`. Từ quy tắc tìm được bài kiểm thử, và từ bài kiểm thử đang đỏ biết ngay quy tắc nào bị vi phạm. Tên nghề là **traceability**. Bài tên `test1`, `testUpdate2` thì khi đỏ không ai biết có nên lo hay không.

> **Hay nhầm.** Kiểm **kết quả nhìn thấy từ bên ngoài**, đừng kiểm cách làm bên trong. Bài kiểu "phải gọi hàm `x` đúng hai lần" sẽ đỏ mỗi lần bạn dọn mã, dù chương trình vẫn đúng. Kiểm thử mà cản trở việc dọn dẹp thì người ta sẽ thôi dọn dẹp.

## 3. Bài nhỏ, bài to

| | Kiểm thử đơn vị | Kiểm thử cả ứng dụng |
|---|---|---|
| Chạy cái gì | Một lớp | Spring, SQL, RocksDB, HTTP |
| Nhanh chậm | Vài mili giây | Từ vài giây tới nửa phút để mở, rồi mỗi bài rất nhanh |
| Đỏ thì biết | Chính xác hỏng ở đâu | Có gì đó hỏng trên đường đi |
| Bắt được | Sai phép tính, sai thứ tự | Quên quyền, sai SQL, sai cấu hình, sai JSON |

Để không phải lặp lại năm dòng ở đầu mỗi lớp, dự án gộp chúng vào **một** annotation:

```java
// AppTest.java
/** Kiểm thử chạy cả ứng dụng, với H2 trong bộ nhớ và một thư mục RocksDB tạm. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(SystemIdentity.class)
public @interface AppTest {}

```

- `@SpringBootTest` mở cả ứng dụng thật.
- `@AutoConfigureMockMvc` cho phép gọi HTTP mà không cần cổng mạng.
- `@ActiveProfiles("test")` nạp `application-test.properties`: H2 trong bộ nhớ, RocksDB ở thư mục tạm.

Mở cả ứng dụng mất từ vài giây tới nửa phút, mà có mấy chục lớp dùng `@AppTest`. Spring **nhớ lại** ứng dụng đã mở và dùng chung cho mọi lớp có **cùng cấu hình**. Dùng chung một annotation nghĩa là cùng cấu hình, nên nhanh hơn nhiều lần so với mỗi lớp tự khai báo hơi khác nhau một chút.

### Dùng thật hay dùng giả

Dự án chạy **RocksDB thật** và **SQL thật** trong kiểm thử, không dùng đồ giả (mock). Vì phần lớn lỗi nằm đúng ở chỗ tiếp giáp: câu SQL viết sai, thứ tự khóa sai, giao dịch đụng nhau. Đồ giả thì luôn trả lời đúng như bạn **tưởng**.

Chỉ những thứ không điều khiển được mới thay bằng máy chủ giả: dịch vụ AI (`FakeModel`, trang 10), máy chủ danh tính của công ty (`IdentityServer`). Chúng vẫn nói HTTP thật.

Có một chỗ H2 **không** thay được PostgreSQL. Hai hệ khác nhau ở cách khóa dòng, kiểu dữ liệu, cách sắp chữ. Vì vậy cùng bộ kiểm thử đó còn được chạy lại trên PostgreSQL, chỉ bằng cách đổi một biến môi trường:

```properties
# src/test/resources/application-test.properties
# Mặc định là H2 trong bộ nhớ. Muốn chạy trên PostgreSQL thì đặt GRAPH_TEST_DB_URL, mỗi lần mở ứng dụng dùng một schema riêng:
# jdbc:postgresql://localhost:5432/graph?currentSchema=s${random.int[100000,999999]}
spring.datasource.url=${GRAPH_TEST_DB_URL:jdbc:h2:mem:${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;LOCK_TIMEOUT=10000;DB_CLOSE_DELAY=-1}
spring.datasource.username=${GRAPH_TEST_DB_USERNAME:sa}
spring.datasource.password=${GRAPH_TEST_DB_PASSWORD:}
```

## 4. Thời gian là một tham số

"Token hết hạn sau 30 ngày". Kiểm thử thế nào, ngủ 30 ngày?

```java
// Tự gõ: DongHo.java
import java.time.*;

public class DongHo {
    record The(String ten, Instant hetHan) {
        static The moi(String ten, int ngay, Clock dongHo) {
            return new The(ten, dongHo.instant().plus(Duration.ofDays(ngay)));
        }

        boolean conDung(Clock dongHo) {
            return dongHo.instant().isBefore(hetHan);
        }
    }

    public static void main(String[] args) {
        Clock homNay = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        The the = The.moi("tro-ly", 30, homNay);
        for (int ngay : new int[]{0, 29, 30, 31}) {
            Clock sau = Clock.offset(homNay, Duration.ofDays(ngay));
            System.out.println("sau " + ngay + " ngày: " + (the.conDung(sau) ? "còn dùng được" : "hết hạn"));
        }
    }
}
```

Kết quả:

```text
sau 0 ngày: còn dùng được
sau 29 ngày: còn dùng được
sau 30 ngày: hết hạn
sau 31 ngày: hết hạn
```

Bí quyết: hàm **không tự hỏi giờ**, mà được đưa giờ vào. Trong dự án cũng vậy: `plans.run(later)` nhận "bây giờ là mấy giờ" từ bên ngoài, nên bài kiểm thử đưa vào *ba ngày sau* mà không phải chờ.

Để ý kết quả ở đúng ngày thứ 30. "Hết hạn sau 30 ngày" thì giây đầu tiên của ngày thứ 30 còn dùng được không? Lỗi hay nấp ở **biên**, nên luôn thử: ngay trước biên, đúng biên, ngay sau biên.

## 5. Để máy nghĩ ra trường hợp bạn không nghĩ tới

Người viết mã cũng là người viết bài kiểm thử. Trường hợp đã quên khi viết mã thì cũng quên khi viết bài. Cách thoát: **sinh ngẫu nhiên**, rồi so cách nhanh với một cách chậm mà chắc.

```java
// Tự gõ: HatGiong.java
import java.util.*;

public class HatGiong {
    /** Nhanh, và có một lỗi. */
    static boolean nhanh(int[] a, int tim) {
        int tu = 0, den = a.length - 1;
        while (tu < den) {
            int giua = (tu + den) / 2;
            if (a[giua] == tim) return true;
            if (a[giua] < tim) tu = giua + 1;
            else den = giua - 1;
        }
        return false;
    }

    /** Chậm mà chắc. */
    static boolean cham(int[] a, int tim) {
        for (int x : a) if (x == tim) return true;
        return false;
    }

    public static void main(String[] args) {
        System.out.println("Thử tay: " + nhanh(new int[]{1, 3, 5, 7, 9}, 5) + " " + nhanh(new int[]{1, 3, 5, 7, 9}, 4));
        long hat = 2026;
        Random r = new Random(hat);
        for (int lan = 1; lan <= 1000; lan++) {
            int[] a = r.ints(r.nextInt(4), 0, 6).sorted().toArray();
            int tim = r.nextInt(6);
            if (nhanh(a, tim) != cham(a, tim)) {
                System.out.println("Lần " + lan + ", hạt giống " + hat + ": tìm " + tim + " trong " + Arrays.toString(a)
                        + " nhanh=" + nhanh(a, tim) + " chậm=" + cham(a, tim));
                return;
            }
        }
        System.out.println("Khớp cả 1000 lần");
    }
}
```

Kết quả:

```text
Thử tay: true false
Lần 11, hạt giống 2026: tìm 2 trong [2] nhanh=false chậm=true
```

Thử tay hai trường hợp đều đúng. Máy tìm ra lỗi sau 11 lần, và đưa ra một ví dụ nhỏ xíu: dãy **một phần tử**. Nhìn vào `while (tu < den)`, khi còn đúng một phần tử thì vòng lặp không chạy. Sửa thành `<=`.

Hai điều bắt buộc phải có:

1. **Hạt giống** (seed). Ngẫu nhiên mà không lặp lại được thì đỏ hôm nay, mai xanh, không ai sửa nổi. In hạt giống ra thì chạy lại đúng lần đó.
2. **Cách chậm phải thật đơn giản**, đơn giản tới mức nhìn là tin.

`RandomPatternTest` làm đúng như vậy với bộ truy vấn: sinh 1.500 câu Cypher trên một đồ thị 6 đỉnh, 11 cạnh, rồi so với cách "thử mọi cách gán":

```java
// query/cypher/RandomPatternTest.java
List<String> slow = new ArrayList<>();
assign(
        vertices,
        edges,
        hops,
        list,
        labels,
        wanted,
        new HashMap<>(),
        0,
        new ArrayList<>(),
        slow,
        compared ? left : -1,
        right);
List<String> fast = lab.run(graph, Language.CYPHER, text.toString()).rows().stream()
        .map(List::toString)
        .sorted()
        .toList();
slow.sort(null);
assertThat(fast).as("hạt giống %d, câu %s", seed, text).isEqualTo(slow);
```

Đọc `.as("hạt giống %d, câu %s", seed, text)`: lúc đỏ, nó in ra đúng những gì cần để làm lại.

Còn khi **không có** cách chậm để so? Thì kiểm một điều **luôn phải đúng**. `RandomOperationsTest` cho sáu luồng cùng lúc thêm, sửa, xóa hàng nghìn lần, rồi kiểm *"các bảng vẫn khớp nhau từng dòng"*. Không ai biết trước kết quả cuối là gì, nhưng dù là gì thì các bảng cũng phải khớp. Điều luôn đúng đó gọi là **invariant**.

## 6. Dựng cảnh trớ trêu

Lỗi khó nhất chỉ hiện ra khi hai việc xảy ra **đúng cùng lúc**, hoặc máy sập **đúng giữa chừng**. Ngồi chờ thì có khi cả năm mới gặp. Nên phải dựng nó lên:

```java
// Trouble.java
/** Một người đã đổi dữ liệu nhưng chưa lưu xong thì việc kia bắt đầu. Trả về kết quả của việc kia. */
public <T> T meanwhile(Runnable change, Callable<T> other) throws Exception {
    try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
        Future<T> answer = transaction.execute(_ -> {
            change.run();
            Future<T> started = thread.submit(other);
            try {
                Thread.sleep(HEAD_START);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return started;
        });
        return answer.get();
    }
}
```

Đọc chậm: mở giao dịch, đổi dữ liệu, **chưa chốt**, cho việc kia bắt đầu, chờ nửa giây để nó kịp đọc bản cũ, rồi mới chốt. Đúng cái khe hẹp mà lỗi mất dữ liệu ở trang 5 chui qua. Dùng nó:

```java
// auth/web/AccountApiTest.java
trouble.meanwhile(
                () -> account("disabled = true"),
                () -> send(own.contentType("application/json"), null, here))
        .andExpect(status().isOk());
assertThat(sql.sql("select disabled from account where username = 'cung.luc'")
                .query(Boolean.class)
                .single())
        .isTrue();
```

Quản trị viên vừa **khóa** tài khoản, đúng lúc người đó đang đổi mật khẩu. Nếu mã đọc cả dòng, sửa mật khẩu, rồi ghi lại cả dòng thì tài khoản **mở khóa trở lại**. Một lỗ hổng bảo mật, và bấm thử bằng tay cả ngày cũng khó gặp.

Còn cảnh máy sập giữa chừng:

```java
// operations/backup/application/BackupTest.java
void planSurvivesCrash() throws Exception {
    Graph graph = graph(5);
    BackupPlan plan = plans.save(graph, "0 0 2 * * *", 2);
    LocalDateTime later = LocalDateTime.now().plusDays(3);
    trouble.crashNextTask();
    plans.run(later);
    assertThat(tasks.last(graph, BackupService.BACKUP)).isEmpty();
    assertThat(planRows.findByGraphId(graph.id()).orElseThrow().nextAt()).isEqualTo(plan.nextAt());
    plans.run(later);
    assertThat(finish(tasks.last(graph, BackupService.BACKUP).orElseThrow()).status())
            .isEqualTo(Task.Status.SUCCESS);
```

"Hẹn lần sau" và "tạo tác vụ" phải cùng thành công hoặc cùng không. Nếu hẹn xong mới sập thì lần sao lưu hôm nay biến mất, và không ai biết. Dòng `isEqualTo(plan.nextAt())` canh đúng điều đó.

`RestartTest` còn đi xa hơn: tắt hẳn ứng dụng giữa lúc đang dựng chỉ mục cho 6.000 đỉnh, mở lại từ đĩa, rồi kiểm rằng chỉ mục vẫn dựng xong và đúng.

> **Hay nhầm.** Kiểm thử nhiều luồng mà chờ bằng `Thread.sleep(…)` rồi hy vọng thì lúc xanh lúc đỏ, gọi là **flaky test**. Hãy chờ **một điều kiện** với **thời hạn**. Bài lúc xanh lúc đỏ tệ hơn không có bài nào, vì nó dạy mọi người bỏ qua màu đỏ.

## 7. Kiểm thử cả kiến trúc

Trang 4 nói `query` được gọi `graphdata`, còn `graphdata` không được gọi ngược lên. Ai nhớ nổi điều đó vào chiều thứ sáu? Hãy để máy nhớ:

```java
// Tự gõ: VongTron.java
import java.util.*;

public class VongTron {
    static final Map<String, List<String>> GOI = new TreeMap<>(Map.of(
            "query", List.of("graphdata", "schema"),
            "graphdata", List.of("schema", "catalog"),
            "schema", List.of("catalog"),
            "catalog", List.of("auth"),
            "auth", List.of()));

    static List<String> vong(String tu, Deque<String> duong) {
        if (duong.contains(tu)) {
            List<String> v = new ArrayList<>(duong);
            v = new ArrayList<>(v.subList(v.indexOf(tu), v.size()));
            v.add(tu);
            return v;
        }
        duong.addLast(tu);
        for (String den : GOI.get(tu)) {
            List<String> v = vong(den, duong);
            if (v != null) return v;
        }
        duong.removeLast();
        return null;
    }

    static void kiem(String khi) {
        List<String> v = null;
        for (String m : GOI.keySet()) if (v == null) v = vong(m, new ArrayDeque<>());
        System.out.println(khi + ": " + (v == null ? "không có vòng" : "HỎNG, vòng " + String.join(" -> ", v)));
    }

    public static void main(String[] args) {
        kiem("Bây giờ");
        GOI.put("auth", List.of("schema")); // ai đó tiện tay gọi ngược lên
        kiem("Sau khi sửa vội");
    }
}
```

Kết quả:

```text
Bây giờ: không có vòng
Sau khi sửa vội: HỎNG, vòng auth -> schema -> catalog -> auth
```

Dự án dùng hai thư viện đọc thẳng file `.class`: **Spring Modulith** cho ranh giới giữa các miền, **ArchUnit** cho các luật tự đặt. Đọc một luật xem, gần như tiếng Anh thường:

```java
// ModuleTest.java
@DisplayName(
        "CHU-12: controller chỉ đổi HTTP rồi gọi dịch vụ, không đụng thẳng vào bảng, kết nối SQL hay kho dữ liệu")
void thinControllers() {
    noClasses()
            .that()
            .areMetaAnnotatedWith(Controller.class)
            .should()
            .dependOnClassesThat(assignableTo(Repository.class)
                    .or(resideInAnyPackage(
                            "java.sql..",
                            "javax.sql..",
                            "org.springframework.jdbc..",
                            "org.springframework.data.jdbc..",
                            "org.rocksdb..",
                            "vn.graphplatform.store..",
                            "vn.graphplatform.catalog.storage..")))
            .check(CLASSES);
}
```

Tám bài trong `ModuleTest` canh những điều sau:

| Bài | Canh điều gì |
|---|---|
| `boundaries` | Miền chỉ gọi miền đã khai báo, không vòng |
| `noCyclesInside` | Các thư mục trong một miền cũng không gọi vòng |
| `contractsStandAlone` | Hợp đồng không gọi vào phần thực hiện |
| `thinControllers` | Controller không đụng SQL hay kho dữ liệu |
| `plainJavaInside` | Phần lõi chỉ là Java, không biết Spring hay HTTP |
| `domainKnowsNoService` | Domain không biết ai dùng nó |
| `coreKnowsNoHttp` | Lõi không dính HTTP, kể cả đi vòng |
| `smallFolders` | Thư mục nào quá 15 file thì phải xem lại |

Bài cuối còn có một cửa thoát tử tế: `CROWDED_FOR_A_REASON`, một danh sách ngoại lệ **phải kèm lý do**. Luật không có cửa thoát thì người ta phá luật; cửa thoát không đòi lý do thì ai cũng đi cửa đó.

> **Bài học.** Tài liệu kiến trúc cũ đi theo thời gian. Kiểm thử kiến trúc thì không: nó sai là đỏ.

## 8. Ba người gác cổng nữa

**JaCoCo** đo **độ phủ**: khi chạy kiểm thử, bao nhiêu dòng đã được đi qua.

```xml
# graph-server/pom.xml
<!-- Sàn chứ không phải đích: thấp hơn mức đang có một chút, để thêm mã mà quên kiểm thử thì bản dựng hỏng. -->
<execution>
  <id>check</id>
  <phase>verify</phase>
  <goals>
    <goal>check</goal>
  </goals>
  <configuration>
    <rules>
      <rule>
        <element>BUNDLE</element>
        <limits>
          <limit>
            <counter>LINE</counter>
            <value>COVEREDRATIO</value>
            <minimum>0.88</minimum>
          </limit>
          <limit>
            <counter>BRANCH</counter>
            <value>COVEREDRATIO</value>
            <minimum>0.75</minimum>
```

Lần đo gần nhất là 94,1% số dòng và 83,3% số nhánh rẽ. Đọc con số này cho đúng: phủ 100% **không** có nghĩa là đúng, nó chỉ nói dòng đó *đã chạy*, không nói *có ai kiểm kết quả*. Nhưng phủ 0% thì chắc chắn là chưa ai thử. Dùng nó để tìm chỗ **bị quên**. Trong dự án, miền `cluster` thấp nhất, 70,5%, và đó đúng là phần khó thử nhất.

**SpotBugs** đọc mã đã biên dịch và tìm những mẫu hay gây lỗi: quên đóng file, so sánh nhầm, ghép chuỗi vào SQL. Nó có báo nhầm, nên có file ngoại lệ, và lại là: mỗi dòng phải có lý do.

```xml
# spotbugs-exclude.xml
<!-- Những báo động giả của SpotBugs. Mỗi dòng phải nói vì sao bỏ qua được; không tìm ra lý do thì sửa mã, đừng thêm vào đây. -->
# …
<!-- Số ngẫu nhiên ở đây để lấy mẫu và để giãn thời gian thử lại, không dùng cho bảo mật. Mật khẩu và token dùng SecureRandom. -->
<Match><Bug pattern="PREDICTABLE_RANDOM,DMI_RANDOM_USED_ONLY_ONCE"/></Match>
```

**CycloneDX** viết ra **SBOM**, danh sách mọi thư viện kèm phiên bản và giấy phép. Hôm nào có tin "thư viện X bản Y có lỗ hổng", bạn trả lời "mình có dùng không" trong một phút, không phải một tuần.

## 9. Tối ưu: đo trước, sửa sau

**Nói đơn giản.** Nhà tắc nước. Thay hết đường ống thì tốn, mà có khi chỉ tắc ở một cái khuỷu. Tìm cái khuỷu trước.

Bảng này là kết quả thật của dự án, đo bằng `SpeedCheck` trên 100 nghìn người và 1 triệu giao dịch:

| Việc | Trước | Sau | Cái khuỷu nằm ở đâu |
|---|---|---|---|
| Đọc một đỉnh | 26 nghìn lần/giây | 354 nghìn | 78% thời gian là hỏi SQL "đồ thị này nằm ở kho nào", lần nào cũng hỏi |
| Nối nhóm rất đông với nhóm rất ít | 4.908 ms | 90 ms | Bắt đầu từ phía đông (trang 7) |
| Nhập cạnh từ CSV | 17 nghìn dòng/giây | 91 nghìn | Chỉ dùng một luồng |
| PageRank | 1,5 giây | 1,2 đến 1,5 giây | Vốn không tắc, sửa không ăn thua |

Dòng đầu đáng nhớ nhất. Ai cũng đoán "đọc đỉnh chậm thì phải chỉnh RocksDB". Đo ra mới biết RocksDB gần như vô can. **Đoán chỗ chậm thì thường đoán sai**, kể cả người viết ra nó.

### Trung bình là lời nói dối lịch sự

```java
// Tự gõ: PhanVi.java
import java.util.*;

public class PhanVi {
    static int phanVi(int[] daXep, double p) {
        return daXep[(int) Math.ceil(p / 100 * daXep.length) - 1];
    }

    public static void main(String[] args) {
        int[] ms = new int[200];
        Arrays.fill(ms, 0, 190, 2);     // 190 yêu cầu chỉ mất 2 ms
        Arrays.fill(ms, 190, 197, 40);  // 7 yêu cầu phải đọc đĩa
        Arrays.fill(ms, 197, 200, 900); // 3 yêu cầu chờ khóa
        Arrays.sort(ms);
        System.out.printf(Locale.ROOT, "trung bình %.1f ms%n", Arrays.stream(ms).average().orElse(0));
        for (double p : new double[]{50, 95, 99}) System.out.printf(Locale.ROOT, "p%.0f        %d ms%n", p, phanVi(ms, p));
        System.out.println("lâu nhất   " + ms[ms.length - 1] + " ms");
    }
}
```

Kết quả:

```text
trung bình 16.8 ms
p50        2 ms
p95        2 ms
p99        900 ms
lâu nhất   900 ms
```

Trung bình 16,8 ms, mà **không có yêu cầu nào** mất 16,8 ms. Người dùng thật thì hoặc thấy 2 ms, hoặc thấy gần một giây. **p99** là con số mà 99 trên 100 yêu cầu nhanh hơn hoặc bằng nó. Người dùng bấm vài chục lần mỗi ngày nên ai rồi cũng gặp p99.

### Canh cho nó đừng chậm lại

Lỗi chậm phổ biến nhất trong ứng dụng dùng SQL là **N+1**: một câu lấy danh sách, rồi mỗi dòng thêm một câu. Mười dòng thì không ai thấy. Dự án canh bằng cách **đếm số câu SQL**:

```java
// RequestCostTest.java
graphs("dem_a", 0, 2);
int admin = asked(get(GRAPHS).param("page_size", "100"), "admin").size();
int reader = asked(get(GRAPHS).param("page_size", "100"), "xem.nhieu").size();
graphs("dem_b", 0, 6);
assertThat(asked(get(GRAPHS).param("page_size", "100"), "admin"))
        .hasSize(admin)
        .hasSizeLessThan(10);
assertThat(asked(get(GRAPHS).param("page_size", "100"), "xem.nhieu"))
        .hasSize(reader)
        .hasSizeLessThan(12);
```

Thêm sáu đồ thị mà số câu SQL không tăng. Vì sao đếm chứ không đo thời gian? Thời gian phụ thuộc máy hôm đó bận hay rảnh, đo trong kiểm thử là tự chuốc flaky test. **Số câu SQL thì lúc nào cũng thế.**

## 10. Đóng gói: từ mã tới thứ chạy được

`mvn package` cho ra **một file `.jar`** chứa cả máy chủ web, thư viện và mã. Chép sang máy có Java là chạy. Giao diện React được dựng riêng thành file tĩnh, máy chủ chỉ việc đưa ra.

**Docker** đi xa hơn một bước: gói luôn cả Java và hệ điều hành tối thiểu, để "chạy trên máy tôi" trở thành "chạy trên mọi máy".

```text
# Dockerfile
FROM maven:3.9-eclipse-temurin-25 AS server
WORKDIR /src
COPY graph-server/pom.xml graph-server/checkstyle.xml graph-server/spotbugs-exclude.xml ./
RUN mvn -q -B dependency:go-offline
COPY graph-server/src ./src
RUN mvn -q -B package -DskipTests && java -Djarmode=tools -jar target/graph-server-*.jar extract --layers --launcher --destination /layers
# …
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --create-home --home-dir /srv/graph graph
# …
USER graph
VOLUME /srv/graph/data
# …
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+ExitOnOutOfMemoryError", "--enable-native-access=ALL-UNNAMED", "org.springframework.boot.loader.launch.JarLauncher"]
```

Năm thói quen tốt nằm trong đó:

1. **Nhiều tầng** (multi-stage): tầng dựng có Maven, tầng chạy chỉ có Java. Gói cuối nhỏ, ít thứ để bị tấn công.
2. **Chép `pom.xml` trước, mã sau.** Thư viện ít đổi, mã đổi liên tục. Docker nhớ lại tầng thư viện, khỏi tải lại mỗi lần sửa một dòng.
3. **Không chạy bằng root.** Bị đột nhập thì kẻ xấu cũng chỉ có quyền của người dùng `graph`.
4. **Dữ liệu ở `VOLUME`**, sống lâu hơn cái hộp. Xóa hộp không mất dữ liệu.
5. **`MaxRAMPercentage=50`**, vì RocksDB còn cần bộ nhớ ngoài heap (trang 2).

`compose.yaml` mô tả hai hộp chạy cùng nhau: máy chủ và PostgreSQL. `depends_on … service_healthy` bảo máy chủ chờ cơ sở dữ liệu **sẵn sàng**, chứ không chỉ chờ nó **khởi động**.

**CI** (Continuous Integration) là một máy khác làm lại toàn bộ các cửa ở trên mỗi khi có người đẩy mã lên. Của dự án này chạy bộ kiểm thử hai lượt, một với H2, một với PostgreSQL, cộng với giao diện.

> **Nói thật.** `Dockerfile`, `compose.yaml` và cấu hình CI của dự án **chưa chạy lần nào**, vì máy phát triển không có Docker và dự án chưa nằm trên GitHub. Chúng được viết theo tài liệu và đọc soát lại. Hãy coi đây là bài tập: bạn sẽ là người đầu tiên chạy chúng, và nhiều khả năng sẽ phải sửa một hai chỗ.

### Cấu hình nằm ngoài mã

```properties
# src/main/resources/application.properties
server.address=${GRAPH_ADDRESS:127.0.0.1}
server.port=${GRAPH_PORT:8080}
# …
graph.admin-password=${GRAPH_ADMIN_PASSWORD:}
```

`${GRAPH_PORT:8080}` nghĩa là: có biến môi trường `GRAPH_PORT` thì dùng, không thì 8080. Cùng một file `.jar` chạy được ở máy bạn, máy thử, máy thật. Mật khẩu không bao giờ nằm trong mã. Để trống mật khẩu admin thì máy tự sinh một cái ngẫu nhiên, chứ **không** có mật khẩu mặc định kiểu `admin/admin`.

## 11. Vận hành: nhìn thấy bên trong khi đang chạy

Người dùng gọi: "Hệ thống chậm lắm." Bạn cần trả lời được: chậm từ lúc nào, việc nào chậm, máy còn sức không.

| Loại | Trả lời câu | Ở đâu |
|---|---|---|
| **Health** | Còn sống không? Nhận việc được chưa? | `/actuator/health` |
| **Metrics** | Bao nhiêu, nhanh chậm thế nào? | `/actuator/prometheus`, trang Vận hành |
| **Log** | Chuyện gì đã xảy ra? | Nhật ký của máy chủ |
| **Audit** | **Ai** đã làm gì, lúc nào? | Trang Nhật ký thao tác |

Cứ mười giây, `MetricsRecorder` ghi lại một mẫu:

```java
// operations/monitor/application/MetricsRecorder.java
@Scheduled(fixedRateString = "10s")
public synchronized void record() {
    Total now = total();
    long requests = now.requests - before.requests;
    double seconds = Math.max(1, now.nanos - before.nanos) / 1e9;
    Runtime java = Runtime.getRuntime();
    samples.addLast(new Sample(
            LocalDateTime.now(),
            Math.max(0, system.getProcessCpuLoad()),
            java.totalMemory() - java.freeMemory(),
            requests / seconds,
            requests == 0 ? 0 : (now.milliseconds - before.milliseconds) / requests,
            now.errors - before.errors,
            running.list().size()));
    if (samples.size() > REMEMBERED) {
        samples.removeFirst();
    }
    before = now;
}
```

Mẹo đáng học nằm ở `now.requests - before.requests`. Bộ đếm của Micrometer chỉ **tăng mãi**. Muốn biết "mỗi giây bao nhiêu yêu cầu" thì lấy hai lần đo trừ nhau rồi chia cho thời gian. Mọi hệ thống theo dõi đều làm như vậy.

### Từ chối cũng là một cách giúp

Bộ nhớ sắp hết. Cứ nhận thêm việc thì tất cả cùng chết. `MemoryGuard` chọn cách khác:

```java
// operations/monitor/application/MemoryGuard.java
public boolean isFull() {
    if (kept <= limit) {
        return false;
    }
    long last = cleaned.get();
    long now = System.nanoTime();
    if (now - last >= CLEAN_EVERY && cleaned.compareAndSet(last, now)) {
        collected(cleaning.getAsDouble());
    }
    return kept > limit;
}
```

```java
// operations/monitor/web/MemoryInterceptor.java
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    // Lượt ASYNC là phần kết của một yêu cầu đã nhận từ trước, phải để nó trả lời cho xong.
    boolean finishing = request.getDispatcherType() == DispatcherType.ASYNC;
    if (!finishing && memory.isFull()) {
        throw busy("Máy chủ sắp hết bộ nhớ nên tạm không nhận việc mới, hãy thử lại sau ít phút");
    }
    return true;
}
```

Người mới tới nhận câu "thử lại sau ít phút", người đang làm dở được làm xong. Tên nghề là **load shedding**. Và trước khi từ chối, nó dọn rác thật kỹ một lần rồi **xem lại**: con số "đang dùng 95%" thường gồm rất nhiều rác chưa dọn, tin ngay là đuổi khách oan.

### Tắt cũng phải biết cách

Rút điện thì RocksDB vẫn an toàn nhờ WAL (trang 5). Nhưng tắt tử tế thì tốt hơn: thôi nhận việc mới, chờ việc đang làm xong, đóng kho. Vì vậy `compose.yaml` có `stop_grace_period: 60s`.

## 12. Đi trọn một vòng: thêm một tính năng

Giả sử cần: *"Đếm xem An có bao nhiêu người quen."* Đây là thứ tự làm việc nên có:

1. **Viết quy tắc bằng lời.** Đếm cạnh đi ra, đi vào, hay cả hai? Người bị ẩn với người hỏi thì có tính không? Phần lớn lỗi sinh ra ở bước này chứ không phải ở bước viết mã.
2. **Viết bài kiểm thử, xem nó đỏ.** Bài chưa bao giờ đỏ thì chưa chắc đã kiểm được gì.
3. **Viết mã ít nhất để nó xanh**, đặt đúng tầng (trang 4): luật ở `domain`, điều phối ở `application`, HTTP ở `web`.
4. **Thử người không có quyền** (trang 3) và **hai người cùng lúc** (trang 5).
5. **Dọn lại mã** trong khi các bài vẫn xanh.
6. `mvn verify`. Cửa nào đỏ thì sửa, đừng nới cửa.
7. **Dùng thử như người dùng**, bấm tận tay. Kiểm thử xanh hết mà nút bấm không ăn là chuyện có thật.
8. Cập nhật tài liệu.

## 13. Những gì chưa có, nói cho rõ

- Docker, compose, CI: chưa chạy lần nào.
- Chưa có kiểm thử tự động cho lớp nhận vai máy chính của cụm (`Leadership`, `SqlFence`). Mới thử bằng tay với ba tiến trình trên một máy.
- Tốc độ mới đo trên một máy 8 nhân. Chưa so trực tiếp với HugeGraph hay Neo4j thật.
- Chưa có ai ngoài người viết dùng nó lâu dài. Không bài kiểm thử nào thay được điều đó.

## 14. Bài tập

1. Sửa `while (tu < den)` thành `<=` trong `HatGiong`. Chạy với 1.000 lần, rồi 1.000.000 lần.
2. Trong `VongTron`, thêm miền `ai` gọi `query` và `auth`. Có vòng không?
3. Độ phủ của một hàm là 100% mà hàm vẫn sai. Viết một ví dụ ba dòng.
4. `RequestCostTest` kiểm "số câu SQL không tăng khi thêm đồ thị". Vì sao nó gọi địa chỉ đó **một lần trước** rồi mới đếm?
5. Đồng nghiệp hạ sàn độ phủ từ 0,88 xuống 0,80 "để kịp giao hàng". Bạn nói gì?
6. Chạy `mvn test "-Dtest=ModuleTest"`. Rồi cho một controller bất kỳ thêm một trường kiểu `JdbcClient`, chạy lại, đọc câu báo lỗi. Nhớ trả lại như cũ.

### Lời giải

1. Khớp cả hai lần. Chú ý: vẫn chưa **chứng minh** được là đúng, chỉ là rất khó còn sai trong phạm vi đã sinh (dãy dài tối đa 3, số từ 0 tới 5). Muốn chắc hơn thì mở rộng phạm vi.
2. Không. `ai` đứng trên cùng, không ai gọi ngược lại nó.
3. `int chia(int a, int b) { return a * b; }` với bài kiểm `chia(1, 1) == 1`. Mọi dòng đã chạy, và bài vẫn xanh.
4. Lần đầu còn phải nạp những thứ sẽ được nhớ lại (cache). Tính cả nó thì con số nói về "lần đầu", không nói về "mọi lần sau".
5. Sàn đang có thấp hơn mức thật tới 6 điểm. Tụt xuống dưới nghĩa là vừa thêm rất nhiều mã không ai thử. Hỏi xem mã đó là gì, thử những phần nguy hiểm nhất trước, đừng hạ sàn.
6. ArchUnit in ra tên luật bằng lời, rồi tên lớp và trường vi phạm. Đó là lý do tên luật nên viết cho người đọc.

## 15. Nhớ lại nhanh

- Mỗi cửa bắt một loại lỗi. Cửa càng sớm thì sửa càng rẻ.
- Chuẩn bị, làm, kiểm. Mỗi bài tự đứng một mình.
- Đưa thời gian, số ngẫu nhiên, hạt giống từ ngoài vào.
- Không có cách chậm để so thì kiểm một điều luôn đúng.
- Lỗi tranh chấp phải dựng lên, đừng chờ nó tới.
- Độ phủ dùng để tìm chỗ bị quên, không phải để khoe.
- Đo rồi mới tối ưu. Nhìn p99, đừng nhìn trung bình.
- Chưa thử thì nói là chưa thử.

## Kết

Bạn vừa đi hết một vòng đời của câu "An quen Bình": là một `record` trong Java, là 23 byte khóa trong RocksDB, là một mẫu trong Cypher, là một dòng nhật ký gửi sang hai máy khác, là một nguồn `[1]` trong câu trả lời của AI, và là một dòng xanh trong kết quả kiểm thử.

Bước tiếp theo không phải là đọc thêm. Hãy chọn **một** thứ nhỏ, sửa nó, làm nó đỏ, rồi làm nó xanh. Trang [Bắt đầu học](00-mo-dau.md) có danh sách việc nên thử, xếp từ dễ tới khó.

# Trang 9. Đưa dữ liệu vào, báo thay đổi ra

Ngoài đời, "An quen Bình" không tự nhiên có trong đồ thị. Nó là một dòng trong file Excel của phòng nhân sự, một bản ghi trong bảng SQL, hay một tin đang chạy qua Kafka. Trang này nói về hai chiều:

```text
file CSV, Excel, JSON ┐
bảng SQL              ├──> đọc ──> đổi kiểu ──> ghi vào đồ thị ──> báo ra Kafka ──> hệ thống khác
topic Kafka           ┘    (Extract)  (Transform)     (Load)
```

Ba chữ **Extract, Transform, Load** ghép lại thành **ETL**, tên nghề của việc này. Nghe thì đơn giản. Phần khó nằm ở bốn câu:

1. File có vài dòng hỏng thì bỏ cả file hay bỏ vài dòng?
2. Đang nhập dòng thứ 6 triệu thì mất điện. Làm lại từ đầu?
3. Chạy lại thì có bị nhập trùng không?
4. Hệ thống bên ngoài đang chết thì thay đổi có bị mất không?

| Khái niệm | Ở đâu trong dự án |
|---|---|
| Nguồn dữ liệu khác nhau, một cách dùng | `ingest/connector/Source` |
| Đọc từng dòng, đọc tiếp từ chỗ dở | `ingest/format/RowReader` |
| Nhập theo đợt, không mất, không trùng | `ingest/load/Importer` |
| Chia một đợt cho nhiều luồng | `ingest/load/Splitter` |
| Bảng quan hệ thành đồ thị | `ingest/relational/domain/GraphPlanner`, `ColumnProfile` |
| Đọc từ Kafka | `ingest/connector/KafkaSource` |
| Gửi ra Kafka | `graphdata/outbox/OutboxService`, `ingest/publish/integration/ChangeSender` |
| Việc chạy nền | `task/application/TaskRunner` |

## 1. Năm loại nguồn, một giao diện

**Nói đơn giản.** Vòi nước nhà bạn không quan tâm nước từ sông hay từ giếng. Miễn là đường ống có đúng cỡ.

```java
// ingest/connector/Source.java
/**
// …
 * Cách đọc một loại nguồn dữ liệu. Thêm một loại nguồn là thêm một lớp thực hiện interface này.
 *
 * @param <C> cấu hình của loại nguồn này, không gồm mật khẩu
 */
public interface Source<C> {
    /** Dữ liệu lấy từ đâu. */
    enum Type {
        FILE,
        HDFS,
        DATABASE,
        KAFKA,
        GRAPH
    }
// …
/** Nối tới nguồn. Báo lỗi nếu không nối được. */
RowReader open(String space, C config, String password, Part part);
```

Mọi nguồn cuối cùng đưa ra một `RowReader`: hỏi `next()` thì được dòng kế tiếp. Phần ghi vào đồ thị không biết dữ liệu tới từ đâu. Thêm loại nguồn thứ sáu là thêm **một lớp**, không sửa lớp nào đang có. Đây là mẫu **Strategy** ở trang 4.

```java
// ingest/format/RowReader.java
/** Đang đọc một nguồn. Chỉ một luồng dùng. */
public interface RowReader extends AutoCloseable {
    /** Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau. */
    List<String> columns();

    /** Dòng kế tiếp. Trả về null là hết, hoặc là tạm thời chưa có tin mới nếu đang theo dõi một nguồn chạy liên tục. */
    SourceRow next();

    /**
     * Chỗ ngay sau dòng vừa trả về. Mở lại nguồn với chữ này thì đọc tiếp được từ đó. Null là nguồn này không đánh dấu
     * được chỗ đang đọc.
     */
    String position();
```

Ba điều đáng để ý:

- **Từng dòng một**, không trả về `List<SourceRow>`. File 10 GB mà gom thành `List` thì chết ngay ở dòng thứ vài triệu.
- **`position()`** là chìa khóa của cả trang này: "tôi đã đọc tới đây, lần sau mở lại từ đây". Với CSV nó là số dòng, với bảng SQL là khóa chính cuối cùng, với Kafka là số thứ tự ở từng phân vùng. Bên ngoài chỉ thấy một chuỗi chữ và không cần hiểu.
- **`AutoCloseable`**: file, kết nối, đều phải đóng (trang 1).

## 2. CSV không đơn giản như vẻ ngoài

`line.split(",")` là cách đầu tiên ai cũng viết. Nó hỏng ngay ở dòng này:

```text
NG01,An,"Số 5, ngõ 2","nói ""chào"" rồi đi"
```

Dấu phẩy nằm trong ngoặc kép là chữ, không phải dấu ngăn. Hai dấu `""` liền nhau là một dấu ngoặc kép thật. Một ô còn có thể **xuống dòng** ở giữa. Vì vậy phải đọc từng ký tự và nhớ "đang ở trong hay ngoài ngoặc":

```java
// Tự gõ: DocCsv.java
import java.util.*;

public class DocCsv {
    static List<String> dong(String chu) {
        List<String> o = new ArrayList<>();
        StringBuilder dang = new StringBuilder();
        boolean trongNgoac = false;
        for (int i = 0; i < chu.length(); i++) {
            char c = chu.charAt(i);
            if (trongNgoac) {
                if (c != '"') dang.append(c);
                else if (i + 1 < chu.length() && chu.charAt(i + 1) == '"') {
                    dang.append('"');
                    i++;
                } else trongNgoac = false;
            } else if (c == '"') trongNgoac = true;
            else if (c == ',') {
                o.add(dang.toString());
                dang.setLength(0);
            } else dang.append(c);
        }
        if (trongNgoac) throw new IllegalArgumentException("ngoặc kép mở ra mà không đóng lại");
        o.add(dang.toString());
        return o;
    }

    public static void main(String[] args) {
        String chu = "NG01,An,\"Số 5, ngõ 2\",\"nói \"\"chào\"\" rồi đi\"";
        System.out.println("split : " + List.of(chu.split(",")).size() + " ô");
        System.out.println("đọc kỹ: " + dong(chu).size() + " ô");
        dong(chu).forEach(o -> System.out.println("  [" + o + "]"));
    }
}
```

Kết quả:

```text
split : 5 ô
đọc kỹ: 4 ô
  [NG01]
  [An]
  [Số 5, ngõ 2]
  [nói "chào" rồi đi]
```

`CsvReader` của dự án làm đúng như vậy, thêm hai chi tiết nảy ra từ dữ liệu thật:

```java
// ingest/format/CsvReader.java
// Bỏ qua lỗi này thì mọi dòng phía sau bị nuốt vào một ô, nên phải dừng hẳn.
if (c < 0 || cell.length() == TextInput.LONGEST) {
    throw bad("Dòng %d có dấu ngoặc kép mở ra mà không đóng lại", firstLine);
}
```

Quên một dấu ngoặc kép ở dòng 100 thì chín triệu dòng phía sau trở thành **một ô khổng lồ**. Không chặn lại thì máy chủ hết bộ nhớ, còn người dùng chỉ thấy "nhập được 99 dòng".

Những thứ khác mà dữ liệu thật mang tới: ký tự BOM vô hình ở đầu file, file lưu bằng bảng mã cũ, kiểu xuống dòng `\r\n`, dòng trống, file nén. `FormatTest` có một bài cho mỗi thứ.

> **Excel** không phải file chữ mà là một file nén chứa nhiều file XML. `ExcelFile` dùng thư viện `fastexcel-reader` và đọc dần, không nạp cả bảng. Ngày trong Excel cất dưới dạng số ngày tính từ năm 1900, nên phải xem định dạng của ô mới biết `46000` là tiền hay là ngày.

## 3. Đổi kiểu: chữ thành số, ngày, đúng/sai

CSV chỉ có chữ. "25" phải thành số thì mới hỏi được `tuổi > 24`. `ColumnProfile` xem các giá trị của một cột rồi kết luận:

```java
// ingest/relational/domain/ColumnProfile.java
private static final Pattern WHOLE = Pattern.compile("-?(0|[1-9]\\d{0,17})");
private static final Pattern POINT = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?");
/** Kiểu viết số của Việt Nam: 1.234.567,8. */
private static final Pattern COMMA = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|0|[1-9]\\d*)(,\\d+)?");

private static final Pattern FLAG = Pattern.compile("(?i)true|false");
```

`COMMA` là phần rất Việt Nam: `1.250.000,5` là một triệu hai trăm năm mươi nghìn phẩy năm. Máy viết theo thói quen Mỹ sẽ đọc `900.000` thành chín trăm. Sai một nghìn lần, và **không có lỗi nào hiện ra**.

```java
// Tự gõ: SoVietNam.java
import java.util.List;
import java.util.regex.Pattern;

public class SoVietNam {
    static final Pattern DAU_CHAM = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?");
    static final Pattern DAU_PHAY = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|0|[1-9]\\d*)(,\\d+)?");

    static String doan(List<String> cot) {
        boolean cham = cot.stream().allMatch(o -> DAU_CHAM.matcher(o).matches());
        boolean phay = cot.stream().allMatch(o -> DAU_PHAY.matcher(o).matches());
        if (cham && phay) return "chưa rõ, cần xem thêm";
        return cham ? "kiểu Mỹ" : phay ? "kiểu Việt Nam" : "không phải số";
    }

    static double doc(String o, boolean vietNam) {
        return Double.parseDouble(vietNam ? o.replace(".", "").replace(',', '.') : o);
    }

    public static void main(String[] args) {
        System.out.println(doan(List.of("1.250.000,5", "900.000", "75.000")));
        System.out.println(doan(List.of("12.5", "900.25")));
        System.out.println(doan(List.of("900.000", "75.000")));
        System.out.println(doan(List.of("25", "hai tám")));
        System.out.println(doc("900.000", true) + " và " + doc("900.000", false));
    }
}
```

Kết quả:

```text
kiểu Việt Nam
kiểu Mỹ
chưa rõ, cần xem thêm
không phải số
900000.0 và 900.0
```

Dòng thứ ba là bài học thật: chỉ nhìn một cột thì có khi **không thể biết**. Vì vậy dự án nhìn cả file: cột khác trong cùng file đã viết `1.250.000,5` thì cột này cũng viết kiểu đó.

## 4. Bảng quan hệ thành đồ thị

**Nói đơn giản.** Trong bảng SQL, mối quan hệ được viết bằng cách ghi lại mã của nhau. Trong đồ thị, mối quan hệ là một thứ có thật, vẽ được, đi theo được. Đổi từ cái này sang cái kia có quy tắc:

```java
// ingest/relational/domain/GraphPlanner.java
/**
// …
 * Đề xuất mỗi bảng nên thành gì. Mọi quyết định theo đúng thứ tự ưu tiên này, không có luật nào dựa vào nghĩa của tên
 * cột:
 *
 * <ol>
 *   <li>điều người dùng đã chọn ở lần nhập trước, xem {@link PastImports}</li>
 *   <li>điều nguồn khai báo: khóa chính, khóa ngoại</li>
 *   <li>điều máy thấy trong dữ liệu thì chỉ kèm theo làm gợi ý, chưa dùng tới khi người dùng đồng ý</li>
 * </ol>
 *
 * <p>Từ khóa đã khai báo thì đổi thẳng sang đồ thị:
 *
 * <ul>
 *   <li>bảng có khóa chính là một loại đỉnh</li>
 *   <li>bảng mà khóa chính gồm đúng hai khóa ngoại chỉ để nối hai bảng, nên là một loại cạnh</li>
 *   <li>mỗi khóa ngoại còn lại là một loại cạnh, mang tên cột, đi theo chiều cột trỏ tới</li>
 *   <li>bảng có khóa chính cũng là khóa ngoại thì chỉ ghi thêm thông tin cho đỉnh của bảng kia</li>
 * </ul>
 */
public final class GraphPlanner {
```

Áp vào ví dụ của ta, với hai file:

```text
nguoi.csv                              quen_biet.csv
mã người,họ tên,tuổi,tiền gửi          mã người,mã người quen,từ năm
NG01,An,25,"1.250.000,5"               NG04,NG01,2021
NG02,Bình,30,"900.000"                 NG01,NG02,2020
NG03,Chi,28,"75.000"                   NG02,NG03,2019
NG04,Dung,22,"12.500,75"               NG01,NG03,2022
```

File không khai báo khóa hay quan hệ. `FileTables` chỉ đếm được những gì có trong dữ liệu, rồi đưa ra **gợi ý kèm số đếm**:

| File | Máy thấy gì |
|---|---|
| `nguoi.csv` | Cột đầu `mã người` không lặp, các giá trị cùng một dáng NG + số. Chọn sẵn làm khóa |
| `quen_biet.csv` | Cột `mã người` có 3 trên 3 giá trị khác nhau nằm trong khóa của `nguoi`. Cột `mã người quen` có 3 trên 3 |

Hai cột kia có đúng là quan hệ hay không thì máy không tự quyết. Người dùng đồng ý với cả hai thì `quen_biet` thành loại **cạnh** nối `nguoi` với `nguoi`, vì khóa của nó gồm đúng hai mối nối. Cột `tuổi` thành số nguyên, `tiền gửi` thành số thực kiểu Việt Nam. Bấm dựng thì ra 4 đỉnh và 4 cạnh.

### Vì sao không để máy tự quyết

Bản đầu của phần này tự quyết nhiều hơn. Nó có danh sách chữ "mã", "id", "cccd" để tìm khóa, tự biến cột khớp thành quan hệ và tự thêm chữ `có_` vào tên. Với file mẫu thì đẹp. Với file khác thì sai: một file quen biết mà mỗi người **chỉ quen đúng một người** bị hiểu thành bảng hồ sơ, vì cột `mã người` tình cờ không lặp.

Thêm luật thì chữa được file ấy rồi hỏng ở file sau, vì **dữ liệu chỉ cho biết hai cột khớp nhau, không cho biết khớp nhau nghĩa là gì**. Nghĩa thì chỉ người có dữ liệu mới biết. Nên các luật ấy đã bị bỏ, thay bằng ba điều:

1. Máy nói điều đếm được, kèm con số.
2. Người dùng chọn. `/plan` chỉ **đề xuất**, chưa đụng gì tới đồ thị.
3. Lần nhập sau máy nhớ lựa chọn ấy, đọc từ ánh xạ của việc nhập trước, xem `PastImports`.

> **Bài học thiết kế.** Khi thấy mình viết thêm luật đoán thứ năm, thứ sáu, hãy dừng lại hỏi: thông tin này có nằm trong dữ liệu không? Không có thì đừng đoán, hãy hỏi, và nhớ câu trả lời.

## 5. Nhập mà không sợ mất điện

Đây là phần hay nhất của trang này. Cách làm ngây thơ:

```text
lặp:  đọc 1000 dòng → ghi vào đồ thị → ghi vào sổ "đã nhập tới dòng 1000"
```

Mất điện đúng **giữa** hai bước ghi thì sao? Dữ liệu đã vào, sổ chưa ghi. Chạy lại sẽ nhập lại 1.000 dòng đó. Đổi thứ tự thì ngược lại: sổ ghi rồi mà dữ liệu chưa vào, mất hẳn 1.000 dòng. **Không có thứ tự nào đúng.**

Lời giải: đừng để có "giữa". Ghi dữ liệu **và** chỗ đã đọc trong **cùng một giao dịch**, ở **cùng một kho**.

```java
// ingest/load/Importer.java
/**
// …
 * Đọc nguồn theo từng đợt và ghi vào đồ thị. Mỗi đợt là một giao dịch gồm cả dữ liệu lẫn chỗ đã đọc tới, nên dừng ở bất
 * cứ đâu, kể cả khi mất điện, chạy tiếp cũng không thiếu và không ghi hai lần.
 */
@Component
public class Importer {
// …
editor.note(note(), JSON.writeValueAsString(next));
return next;
```

`editor.note(...)` cất chỗ đã đọc **ngay trong đồ thị**, không phải ở bảng SQL. Nghe hơi lạ, nhưng chính là điểm mấu chốt: hai thứ nằm trong hai cơ sở dữ liệu thì không có một giao dịch nào ôm được cả hai.

```java
// Tự gõ: MotLan.java
import java.util.*;

public class MotLan {
    static final List<Integer> NGUON = List.of(10, 20, 30, 40, 50, 60);

    /** Kho dữ liệu. chot() là một giao dịch: được cả hai hoặc không gì cả. */
    static class Kho {
        long tong;
        int daDoc;

        void chot(long tongMoi, int daDocMoi) {
            tong = tongMoi;
            daDoc = daDocMoi;
        }
    }

    static void ngayTho(Kho kho, int[] so, int matDienSau) {
        for (int i = so[0]; i < NGUON.size(); i += 2) {
            kho.tong += NGUON.get(i) + NGUON.get(i + 1);
            if (i == matDienSau) throw new IllegalStateException("mất điện");
            so[0] = i + 2;
        }
    }

    static void dung(Kho kho, int matDienSau) {
        for (int i = kho.daDoc; i < NGUON.size(); i += 2) {
            long tong = kho.tong + NGUON.get(i) + NGUON.get(i + 1);
            if (i == matDienSau) throw new IllegalStateException("mất điện");
            kho.chot(tong, i + 2);
        }
    }

    public static void main(String[] args) {
        Kho a = new Kho();
        int[] so = {0};
        try {
            ngayTho(a, so, 2);
        } catch (IllegalStateException e) {
            ngayTho(a, so, -1);
        }
        Kho b = new Kho();
        try {
            dung(b, 2);
        } catch (IllegalStateException e) {
            dung(b, -1);
        }
        System.out.println("Đúng phải là 210");
        System.out.println("Sổ để riêng  : " + a.tong);
        System.out.println("Cùng giao dịch: " + b.tong);
    }
}
```

Kết quả:

```text
Đúng phải là 210
Sổ để riêng  : 280
Cùng giao dịch: 210
```

Kiểm thử *"bị ngắt nhiều lần ở chỗ bất kỳ rồi chạy tiếp thì mỗi dòng được tính đúng một lần"* làm đúng thí nghiệm này với bộ nhập thật, và ngắt ở chỗ ngẫu nhiên.

### Các chi tiết khác của `Importer`

- **Hai lượt.** Dòng 1 nói An quen Bình, nhưng Bình ở dòng 900. Cạnh chỉ nối được đỉnh đã có, nên lượt đầu ghi hết đỉnh, lượt sau mới ghi cạnh. Kafka không quay lại được nên phải ghi cả hai trong một lượt.
- **Dòng hỏng đi riêng.** Mỗi dòng "được hết hoặc không được gì", và dòng hỏng không kéo theo dòng khác. Chúng được ghi ra một file kèm **lý do**, để người dùng sửa rồi nhập lại đúng những dòng đó. Quá nhiều dòng hỏng (mặc định 500) thì dừng, vì gần như chắc chắn là chọn nhầm cột.
- **Khởi động chậm.** Đợt đầu dùng một luồng, đợt sau gấp đôi. Ánh xạ sai thì biết ngay từ nghìn dòng đầu tiên.
- **Không tin ai còn sống.** `attempt` là một mã mới cho mỗi lần chạy. Lần chạy cũ còn sót thấy mã đã đổi thì tự dừng. Đây chính là con dấu fencing ở trang 8, dùng ở một quy mô khác.

## 6. Chia một đợt cho nhiều luồng

Hai luồng cùng thêm cạnh vào An sẽ tranh nhau khóa. `Splitter` chia sao cho **các dòng đụng cùng một đỉnh luôn nằm cùng một phần**:

```java
// ingest/load/Splitter.java
/** Dòng nào cùng nhóm với dòng nào: trả về số thứ tự của dòng đại diện cho nhóm. Đây là thuật toán union-find. */
private int[] groups(List<SourceRow> rows) {
    int[] leaders = IntStream.range(0, rows.size()).toArray();
    Map<Object, Integer> first = new HashMap<>();
    for (int i = 0; i < leaders.length; i++) {
        for (Key key : keys) {
            for (Object value : values(key, rows.get(i))) {
                Integer other = first.putIfAbsent(value, i);
                if (other != null) {
                    leaders[leader(leaders, i)] = leader(leaders, other);
                }
            }
        }
    }
    for (int i = 0; i < leaders.length; i++) {
        leaders[i] = leader(leaders, i);
    }
    return leaders;
}
```

Nhận ra không? Đây là **union-find** ở trang 6. Dòng 1 và dòng 5 cùng nói về An thì cùng nhóm; dòng 5 và dòng 9 cùng nói về Bình thì cùng nhóm; vậy cả ba cùng nhóm. Một thuật toán tìm cụm trong mạng xã hội cũng chia được việc cho CPU.

Và nếu đoán sót thì sao? Chú thích của lớp nói rõ: *"sót thì kho dữ liệu thấy hai phần đụng nhau và báo lại"*. Lớp tối ưu được phép sai, vì phía dưới có một lớp **bảo đảm**. Đừng bao giờ để tính đúng của chương trình dựa vào phần tối ưu.

## 7. Đọc từ cơ sở dữ liệu khác

`DatabaseSource` dùng **JDBC**, chuẩn chung của Java để nói chuyện với mọi hệ SQL. Ba điều đáng học:

1. **Hỏi về cấu trúc.** `DatabaseMetaData` cho biết có bảng nào, cột nào, khóa chính, khóa ngoại. Cùng một đoạn mã chạy với PostgreSQL, MySQL, Oracle.
2. **Đọc từng trang theo khóa**, không dùng `OFFSET`. `OFFSET 5000000` bắt máy kia đếm lại năm triệu dòng mỗi lần. `WHERE khóa > ? ORDER BY khóa` thì nhảy thẳng tới chỗ cần. Và "khóa cuối cùng đã đọc" chính là `position()`.
3. **Chỉ đọc.** Kết nối được đặt ở chế độ chỉ đọc. Công cụ nhập không được phép làm hỏng dữ liệu của người ta, dù cấu hình sai.

Còn `AllowedHosts`: người dùng nhập địa chỉ máy bất kỳ, và máy chủ của bạn sẽ nối tới đó. Không chặn thì người ta dùng máy chủ của bạn để dò mạng nội bộ. Lỗ hổng này tên là **SSRF**.

> **Đã thử tới đâu.** Đọc PostgreSQL được kiểm thử với máy chủ thật. MySQL, SQL Server và Oracle có mã nhưng **chưa thử với máy chủ thật**.

## 8. Kafka trong năm phút

**Nói đơn giản.** Bảng tin ở sân chung cư. Ai cũng dán được tin lên, tin mới dán xuống cuối. Mỗi nhà tự nhớ mình đã đọc tới tin nào. Đọc xong không xé tin, nên nhà khác vẫn đọc được, và mình cũng đọc lại được.

| Từ | Nghĩa |
|---|---|
| Topic | Một bảng tin |
| Partition | Bảng chia làm nhiều cột, để nhiều người dán và đọc cùng lúc. **Thứ tự chỉ đúng trong một cột** |
| Offset | Số thứ tự của tin trong cột |
| Producer | Người dán |
| Consumer | Người đọc |
| Consumer group | Một nhà nhiều người, chia nhau đọc các cột |
| Key | Tin cùng khóa luôn vào cùng một cột, nên giữ được thứ tự |

Kafka khác hàng đợi thường ở chỗ **tin không mất khi có người đọc**. Nhờ vậy, đọc lại từ một chỗ cũ là việc bình thường, và mọi kỹ thuật "chạy tiếp từ chỗ dở" ở mục 5 dùng được.

### Đọc vào: `KafkaSource`

```java
// ingest/connector/KafkaSource.java
/**
// …
 * Một topic của Kafka. Đã đọc tới đâu thì ghi cùng giao dịch với dữ liệu trong đồ thị, nên mỗi tin được ghi đúng một
 * lần; số báo lại cho Kafka chỉ để người vận hành Kafka theo dõi.
 */
@Component
public class KafkaSource implements Source<KafkaSource.Config> {
// …
options.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
options.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "none");
options.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
```

Mặc định Kafka tự ghi nhớ "đã đọc tới đâu" sau mỗi vài giây, **bất kể bạn đã xử lý xong hay chưa**. Dự án tắt đi. Chỗ đã đọc nằm trong đồ thị, cùng giao dịch với dữ liệu, đúng như mục 5. Số báo lại cho Kafka chỉ để người vận hành theo dõi.

| Kiểu bảo đảm | Nghĩa | Khi nào xảy ra |
|---|---|---|
| At most once | Có thể mất, không trùng | Ghi "đã đọc" trước khi xử lý |
| At least once | Không mất, có thể trùng | Xử lý xong mới ghi "đã đọc" |
| Exactly once | Không mất, không trùng | Kết quả và "đã đọc" cùng một giao dịch |

Một chi tiết tử tế: máy chủ tắt quá lâu, Kafka đã xóa tin cũ trước khi kịp đọc. Nhiều chương trình lẳng lặng nhảy tới tin mới. Ở đây khoảng bị mất được báo thành **một dòng hỏng** có ghi rõ từ số nào tới số nào.

## 9. Báo thay đổi ra ngoài: Transactional Outbox

Bộ phận khác muốn biết mỗi khi có ai quen ai. Cách ngây thơ:

```text
ghi cạnh vào đồ thị → gửi tin vào Kafka
```

Vẫn cái bẫy ở mục 5, đổi áo mới. Kafka chết đúng lúc đó thì cạnh có mà tin không có. Gửi trước rồi ghi sau thì tin có mà cạnh có thể không ghi được. Hai hệ thống, không giao dịch chung.

**Lời giải: hộp thư đi.** Bạn không chạy ra bưu điện mỗi lần viết xong một lá thư. Bạn bỏ vào hộp thư trước cửa, người đưa thư tới lấy sau. Bưu điện đóng cửa một ngày thì thư vẫn nằm trong hộp.

```java
// graphdata/outbox/OutboxService.java
/**
// …
 * Những thay đổi của đồ thị đang chờ gửi cho hệ thống khác (mẫu <i>Transactional Outbox</i>). Chúng được cất vào kho
 * trong chính giao dịch đã đổi đỉnh, cạnh: dữ liệu ghi được thì chắc chắn có tin, không ghi được thì không có. Gửi đi
 * được rồi mới xóa.
 *
 * <p>Mỗi giao dịch là một dòng. Khóa là một số luôn tăng, lấy lúc giao dịch còn giữ lock của mọi thứ nó đổi, nên hai
 * lần đổi cùng một đỉnh luôn nằm đúng thứ tự.
 */
@Component
public class OutboxService implements GraphChangeReader {
```

Hộp thư là một bảng **trong cùng kho** với dữ liệu, nên cạnh và lá thư được chốt cùng nhau. Rồi `ChangeSender` cứ nửa giây tới lấy một lần:

```java
// ingest/publish/integration/ChangeSender.java
for (int i = 0; i < ROUNDS; i++) {
    List<Row> rows = outbox.first(graph, AT_ONCE);
    if (rows.isEmpty()) {
        return;
    }
    send(graph, rows);
    outbox.sent(graph, rows);
```

Thứ tự ở đây: **gửi trước, xóa sau**. Mất điện ở giữa thì lần sau gửi lại, nên người nhận có thể thấy một tin **hai lần**, nhưng không bao giờ thiếu. Vì vậy mỗi tin mang một số thứ tự cố định (`sequence`), gửi lại vẫn cùng số đó. Người nhận nhớ số lớn nhất đã xử lý và bỏ qua tin cũ. Lại là **idempotent** ở trang 8.

```java
// Tự gõ: HopThu.java
import java.util.*;

public class HopThu {
    static final List<String> DO_THI = new ArrayList<>();
    static final TreeMap<Integer, String> HOP = new TreeMap<>();
    static int soTiep = 1;

    static void themCanh(String canh) {
        DO_THI.add(canh);
        HOP.put(soTiep++, canh);
    }

    static class NguoiNhan {
        int daXuLy = 0;
        final List<String> biet = new ArrayList<>();

        void nhan(int so, String tin) {
            if (so <= daXuLy) {
                System.out.println("  tin " + so + " đã xử lý, bỏ qua");
                return;
            }
            daXuLy = so;
            biet.add(tin);
        }
    }

    static void guiHet(NguoiNhan den, boolean kafkaChet, boolean matDienTruocKhiXoa) {
        for (int so : List.copyOf(HOP.keySet())) {
            if (kafkaChet) {
                System.out.println("  Kafka chết, còn " + HOP.size() + " tin nằm chờ");
                return;
            }
            den.nhan(so, HOP.get(so));
            if (matDienTruocKhiXoa) return;
            HOP.remove(so);
        }
    }

    public static void main(String[] args) {
        NguoiNhan nhan = new NguoiNhan();
        themCanh("Dung quen An");
        themCanh("An quen Bình");
        System.out.println("Lần 1:");
        guiHet(nhan, true, false);
        System.out.println("Lần 2, mất điện sau khi gửi tin đầu:");
        guiHet(nhan, false, true);
        System.out.println("Lần 3:");
        guiHet(nhan, false, false);
        System.out.println("Đồ thị : " + DO_THI);
        System.out.println("Bên kia: " + nhan.biet + ", hộp còn " + HOP.size());
    }
}
```

Kết quả:

```text
Lần 1:
  Kafka chết, còn 2 tin nằm chờ
Lần 2, mất điện sau khi gửi tin đầu:
Lần 3:
  tin 1 đã xử lý, bỏ qua
Đồ thị : [Dung quen An, An quen Bình]
Bên kia: [Dung quen An, An quen Bình], hộp còn 0
```

Tin viết theo chuẩn **CloudEvents**, để bên nhận dùng được thư viện có sẵn. Khóa của tin là ID của đỉnh hay cạnh, nên hai lần đổi cùng một người luôn vào cùng phân vùng và tới đúng thứ tự.

## 10. Việc chạy nền và lịch

Nhập sáu triệu dòng không thể bắt người dùng ngồi chờ một yêu cầu HTTP. Nó thành một **tác vụ** (`task`), và người dùng xem tiến độ.

`TaskRunner` lấy việc từ một bảng SQL chứ không từ một `Queue` trong bộ nhớ. Tắt máy thì hàng đợi vẫn còn. Đọc phương thức `run` của nó sẽ thấy ba kinh nghiệm:

```java
// task/application/TaskRunner.java
// Việc của hệ thống thì phải làm cho xong, nếu không chỉ mục hay dữ liệu sẽ dở dang.
check(
        task.system() || task.attempts() < ATTEMPTS,
        "Máy chủ đã tắt đột ngột %d lần trong lúc chạy việc này nên không tự chạy lại nữa. "
                + "Hãy thu hẹp việc cần làm rồi gửi lại",
        task.attempts());
// Việc của người gửi thì chạy với đúng quyền họ đang có lúc này, không phải lúc gửi.
Object answer = CurrentUser.as(task.system() ? CurrentUser.SYSTEM : task.creator(), () -> handler.run(run));
```

1. **Việc làm sập máy chủ thì không được chạy lại mãi.** Một việc ăn hết bộ nhớ → máy chủ chết → khởi động lại → chạy lại việc đó → chết. Đếm số lần, quá ba thì thôi. Dự án từng có đúng lỗi này.
2. **Chạy với quyền của người gửi, tính theo lúc này.** Người đó nghỉ việc từ hôm qua thì việc hẹn hôm nay phải bị từ chối.
3. **Phân biệt bị hủy, bị tắt, và bị lỗi.** Ba kết cục cần ba cách xử lý.

Lịch chạy (`@Scheduled` với biểu thức cron) nằm ở `ImportScheduler` và `BackupPlans`. Máy chủ tắt ba ngày rồi bật lại thì chỉ chạy bù **một** lần, không phải ba.

> **Vì sao không dùng Spring Batch?** Spring Batch cho đúng những thứ ở mục 5: đọc theo đợt, nhớ chỗ dở, chạy lại. Nhưng nó cất chỗ dở ở **SQL**, trong khi dữ liệu nằm ở RocksDB, nên hai thứ không chung giao dịch. Phần quan trọng nhất vẫn phải tự viết, thêm thư viện chỉ thêm một thứ phải học. Nếu đích đến của bạn là SQL thì Spring Batch là lựa chọn tốt, nên học.

## 11. Bài tập

1. Cho `DocCsv` nhận dấu ngăn bất kỳ, ví dụ `;` hay `\t`.
2. Trong `MotLan`, đổi `ngayTho` thành ghi sổ **trước** rồi mới cộng. Kết quả sai theo hướng nào?
3. Bảng `đơn hàng(mã, mã khách, mã sản phẩm, số lượng)` nên thành đỉnh hay cạnh? Có khóa chính riêng là `mã`.
4. Vì sao `ChangeSender` dừng sau 20 vòng dù hộp thư còn tin?
5. Hai tin về cùng một người, một tin về người khác. Tin nào chắc chắn tới trước tin nào?
6. Đọc bảng 10 triệu dòng, mỗi trang 1.000 dòng, bằng `OFFSET`. Máy kia phải bước qua tổng cộng khoảng bao nhiêu dòng?

### Lời giải

1. Thêm tham số `char ngan` và thay `','`. Dự án dùng `String` để có thể nhận cả dấu ngăn dài hơn một ký tự.
2. Thiếu: 30 + 40 bị mất, còn 140.
3. Đỉnh, với hai cạnh tới khách và sản phẩm. Nó có khóa riêng và nối hai bảng **khác nhau**. Đọc `isJoin` trong `GraphPlanner`: chỉ khi khóa chính gồm đúng hai khóa ngoại thì mới thành cạnh.
4. Để một đồ thị đổi liên tục không chiếm hết lượt của những đồ thị khác. Chú thích ngay trên hằng số `ROUNDS` nói điều đó.
5. Hai tin về cùng một người giữ đúng thứ tự với nhau. Tin về người kia có thể nằm ở phân vùng khác nên không biết trước hay sau.
6. 0 + 1.000 + 2.000 + … ≈ 10.000 × 10.000.000 / 2 = 50 tỷ dòng. Đọc theo khóa thì đúng 10 triệu.

## 12. Nhớ lại nhanh

- Đọc từng dòng, đừng gom cả file.
- "Đã đọc tới đâu" phải nằm cùng giao dịch với dữ liệu.
- Hai hệ thống không có giao dịch chung. Outbox biến việc đó thành một giao dịch cộng một lần gửi có thể làm lại.
- Dòng hỏng thì để riêng kèm lý do, đừng dừng cả việc và cũng đừng lẳng lặng bỏ.
- Dữ liệu không nói thì đừng đoán: nêu số liệu, để người chọn, rồi nhớ lựa chọn ấy.
- Phần tối ưu được phép sai, phần bảo đảm thì không.

[Trang sau](10-ai.md): hỏi đồ thị bằng tiếng Việt thường, và để AI giúp mà không để nó làm bừa.

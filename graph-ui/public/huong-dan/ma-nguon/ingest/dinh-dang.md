# Đọc CSV, Excel, JSON

Thuộc module [`ingest`](../ingest.md).

Trang này có 8 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`CsvReader.java`](#csvreaderjava) | Lớp | Đọc CSV và những file chữ có dấu ngăn cột. |
| [`CsvWriter.java`](#csvwriterjava) | Lớp | Viết CSV để máy đọc lại được. |
| [`ExcelFile.java`](#excelfilejava) | Lớp | Đổi file Excel (.xlsx) thành CSV ngay khi tải lên, nên mọi việc về sau chỉ gặp CSV. |
| [`Format.java`](#formatjava) | Record | Cách viết dữ liệu trong một file hoặc trong một tin Kafka. |
| [`JsonReader.java`](#jsonreaderjava) | Lớp | Đọc file JSON: một danh sách các đối tượng, hoặc mỗi dòng một đối tượng. |
| [`RowReader.java`](#rowreaderjava) | Interface | Đang đọc một nguồn. |
| [`SourceRow.java`](#sourcerowjava) | Record | Một dòng đọc được từ nguồn. |
| [`TextInput.java`](#textinputjava) | Lớp | Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm. |

## `CsvReader.java`

*Lớp, 161 dòng, `ingest/format/CsvReader.java`.*

Đọc CSV và những file chữ có dấu ngăn cột. Chỗ đang đọc là số dòng dữ liệu đã qua.

CSV trông đơn giản nhưng có bẫy: một ô có thể chứa dấu phẩy, dấu nháy, thậm chí xuống dòng, miễn là nằm trong ngoặc kép. Vì vậy không thể cắt bằng `split(",")`.

```text
id,ten,dia_chi
1,"Nguyễn Văn An","12 Lý Thường Kiệt, Hà Nội"
2,"Quán ""Ngon""",Huế
```

Dòng 3 có ô tên là: `Quán "Ngon"`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 13
final class CsvReader implements RowReader {
    private final TextInput in;
    private final String delimiter;
    private final boolean quotes;
    private final long to;
    private final StringBuilder cell = new StringBuilder();
    private List<String> columns;
    private List<String> first;
    private long firstLine;
    private long count;
```

- **Dòng 13.** `implements`: [`RowReader`](#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 14.** `in`: [`TextInput`](#textinputjava). Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 18.** `private final StringBuilder cell = new StringBuilder();`: Dùng lại một bộ gom chữ cho mọi ô. File mười triệu ô thì bớt được mười triệu lần tạo.
- **Dòng 19.** `columns`: danh sách có thứ tự.
- **Dòng 20.** `private List<String> first;`: File không có dòng tên cột thì dòng đầu là dữ liệu. Đã lỡ đọc để đếm cột nên cất lại, trả ra sau.

### `CsvReader (tạo)`

*Ai gọi: [`Format.read`](#formatread).*

```java 24
CsvReader(TextInput in, Format format, long from, long to) {
    this.in = in;
    this.delimiter = format.delimiter();
    this.quotes = format.quotes();
    this.to = to;
    firstLine = in.line();
    List<String> start = record();
    if (format.header()) {
        check(start != null, "File không có dòng nào");
        columns = names(start);
    } else {
        first = start;
        columns = format.columns();
        if (columns.isEmpty() && start != null) {
            columns = names(Collections.nCopies(start.size(), ""));
        }
    }
    while (count < from && nextRecord() != null) {
        count++;
    }
}
```

- **Dòng 25.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 30.** [`CsvReader.record`](#csvreaderrecord): Các ô của dòng kế tiếp, bỏ qua dòng trống.
- **Dòng 32.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 33.** [`CsvReader.names`](#csvreadernames): Cột không có tên thì đặt theo thứ tự.
- **Dòng 41.** `while (count < from && nextRecord() != null) {`: Chạy tiếp từ dòng 5000: đọc và bỏ 5000 dòng. CSV không nhảy cóc được vì không biết dòng thứ 5000 nằm ở byte nào.

### `CsvReader.columns`

*Làm theo lời hứa của [`RowReader.columns`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](noi-nguon.md#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 46
@Override
public List<String> columns() {
    return columns;
}
```

- **Dòng 46.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `CsvReader.next`

*Làm theo lời hứa của [`RowReader.next`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác. Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 51
@Override
public SourceRow next() {
    if (count >= to) {
        return null;
    }
    List<String> cells = nextRecord();
    if (cells == null) {
        return null;
    }
    count++;
    return row("" + firstLine, cells, columns);
}
```

- **Dòng 53.** `if (count >= to) {`: File lớn được chia khúc cho nhiều luồng. Đọc tới cuối khúc của mình thì dừng.
- **Dòng 61.** `row("" + firstLine, cells, columns)`: Kèm số dòng trong file, để khi có dòng hỏng thì chỉ đúng chỗ.

### `CsvReader.row`

*Ai gọi: [`CsvReader.next`](#csvreadernext).*

```java 64
private static SourceRow row(String place, List<String> cells, List<String> columns) {
    Map<String, Object> values = LinkedHashMap.newLinkedHashMap(columns.size());
    for (int i = 0; i < Math.min(cells.size(), columns.size()); i++) {
        values.put(columns.get(i), cells.get(i));
    }
    String problem = cells.size() == columns.size()
            ? null
            : "Dòng có %d ô, cần %d ô".formatted(cells.size(), columns.size());
    return new SourceRow(place, values, problem);
}
```

- **Dòng 66.** `Math.min(cells.size(), columns.size())`: Dòng thiếu hoặc thừa ô vẫn được trả ra kèm lý do, để người dùng thấy và sửa. `min` của `Math`: lấy số nhỏ hơn.
- **Dòng 71.** `formatted` của `String`: điền giá trị vào chỗ `%s`, `%d`.

### `CsvReader.position`

*Làm theo lời hứa của [`RowReader.position`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 75
@Override
public String position() {
    return "" + count;
}
```

### `CsvReader.percent`

*Làm theo lời hứa của [`RowReader.percent`](#rowreaderpercent). Ai gọi: [`HdfsSource.Reader.percent`](noi-nguon.md#hdfssourcereaderpercent), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `FormatTest`.*

```java 80
@Override
public int percent() {
    return in.percent();
}
```

### `CsvReader.close`

*Làm theo lời hứa của [`RowReader.close`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`HdfsSource.Reader.close`](noi-nguon.md#hdfssourcereaderclose).*

```java 85
@Override
public void close() {
    in.close();
}
```

### `CsvReader.nextRecord`

*Ai gọi: [`CsvReader`](#csvreader-tạo), [`CsvReader.next`](#csvreadernext).*

```java 90
private List<String> nextRecord() {
    if (first != null) {
        List<String> start = first;
        first = null;
        return start;
    }
    return record();
}
```

### `CsvReader.record`

Các ô của dòng kế tiếp, bỏ qua dòng trống. Null là hết.

*Ai gọi: [`CsvReader`](#csvreader-tạo), [`CsvReader.nextRecord`](#csvreadernextrecord).*

```java 100
private List<String> record() {
    while (in.peek() == '\n' || in.peek() == '\r') {
        in.next();
    }
    if (in.peek() < 0) {
        return null;
    }
    firstLine = in.line();
    List<String> cells = new ArrayList<>(columns == null ? 8 : columns.size());
    while (true) {
        cells.add(cell());
        if (!in.at(delimiter)) {
            break;
        }
        in.skip(delimiter.length());
    }
    if (in.next() == '\r' && in.peek() == '\n') {
        in.next();
    }
    return cells;
}
```

- **Dòng 101.** `while (in.peek() == '\n' || in.peek() == '\r') {`: Bỏ dòng trống.
- **Dòng 108.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 111.** [`TextInput.at`](#textinputat): Những chữ sắp đọc có đúng là `text` không.
- **Dòng 116.** `if (in.next() == '\r' && in.peek() == '\n') {`: Windows xuống dòng bằng hai ký tự, Linux bằng một. Nhận cả hai.

### `CsvReader.cell`

*Ai gọi: [`CsvReader.record`](#csvreaderrecord).*

```java 122
private String cell() {
    cell.setLength(0);
    if (quotes && in.peek() == '"') {
        in.next();
        while (true) {
            int c = in.next();
            // Bỏ qua lỗi này thì mọi dòng phía sau bị nuốt vào một ô, nên phải dừng hẳn.
            if (c < 0 || cell.length() == TextInput.LONGEST) {
                throw bad("Dòng %d có dấu ngoặc kép mở ra mà không đóng lại", firstLine);
            }
            if (c == '"') {
                if (in.peek() != '"') {
                    break;
                }
                in.next();
            }
            cell.append((char) c);
        }
    }
    for (int c; (c = in.peek()) >= 0 && c != '\n' && c != '\r' && !in.at(delimiter); in.next()) {
        if (cell.length() == TextInput.LONGEST) {
            throw bad("Dòng %d có ô dài quá %,d chữ, hãy xem lại dấu ngăn cột", firstLine, TextInput.LONGEST);
        }
        cell.append((char) c);
    }
    return cell.toString();
}
```

- **Dòng 133.** `if (in.peek() != '"') {`: Hai dấu nháy liền nhau là một dấu nháy thật. Một dấu thì là hết ô.
- **Dòng 138.** `append` của `StringBuilder`: nối thêm vào cuối, không tạo chuỗi mới mỗi lần.

### `CsvReader.names`

Cột không có tên thì đặt theo thứ tự.

*Ai gọi: [`CsvReader`](#csvreader-tạo).*

```java 151
private static List<String> names(List<String> header) {
    List<String> names = new ArrayList<>();
    for (String name : header) {
        names.add(name.isBlank() ? "cột " + (names.size() + 1) : name.strip());
    }
    for (int i = 0; i < names.size(); i++) {
        check(names.indexOf(names.get(i)) == i, "File có hai cột cùng tên '%s'", names.get(i));
    }
    return List.copyOf(names);
}
```

- **Dòng 153.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 154.** `isBlank` của `String`: trống hoặc toàn dấu cách. `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 157.** `names.indexOf(names.get(i)) == i`: `indexOf` trả vị trí **đầu tiên**. Khác `i` nghĩa là tên này đã xuất hiện trước đó.
- **Dòng 159.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

## `CsvWriter.java`

*Lớp, 31 dòng, `ingest/format/CsvWriter.java`.*

Viết CSV để máy đọc lại được. Giá trị giữ nguyên từng chữ, nên khác với file kết quả thuật toán, ở đây không thêm dấu nháy trước những ô giống công thức Excel.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

### Khai báo

```java 11
public final class CsvWriter {
    /** Excel nhìn chữ này để biết file là UTF-8. */
    public static final String BOM = "\uFEFF";

    private CsvWriter() {}
```

### `CsvWriter.line`

*Ai gọi: [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`ErrorFile.write`](nap.md#errorfilewrite).*

```java 17
public static String line(Collection<?> cells) {
    return cells.stream().map(CsvWriter::cell).collect(Collectors.joining(",", "", "\r\n"));
}
```

- **Dòng 18.** `Collectors.joining(",", "", "\r\n")`: Ba phần: dấu nối, phần đầu, phần cuối. Chuẩn CSV (RFC 4180) xuống dòng bằng `\r\n`. `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `CsvWriter.cell`

*Ai gọi: [`CsvWriter.line`](#csvwriterline).*

```java 21
private static String cell(Object value) {
    String text = switch (value) {
        case null -> "";
        // Cùng cách viết với ô nhiều giá trị khi nhập vào.
        case List<?> list -> list.stream().map(SourceRow::text).collect(Collectors.joining(","));
        default -> SourceRow.text(value);
    };
    boolean plain = text.chars().noneMatch(c -> c == ',' || c == '"' || c == '\n' || c == '\r');
    return plain ? text : '"' + text.replace("\"", "\"\"") + '"';
}
```

- **Dòng 22.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 23.** `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 25.** [`SourceRow.text`](#sourcerowtext): Dạng chữ của một ô.
- **Dòng 28.** `chars` của `String`: đi qua từng ký tự.

## `ExcelFile.java`

*Lớp, 219 dòng, `ingest/format/ExcelFile.java`.*

Đổi file Excel (.xlsx) thành CSV ngay khi tải lên, nên mọi việc về sau chỉ gặp CSV.

File `.xlsx` thật ra là một file **zip** chứa nhiều file XML. Lớp này đổi nó thành CSV ngay khi tải lên, nên phần còn lại của hệ thống không cần biết Excel là gì.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `BufferedWriter` (ghi chữ từng cục lớn cho nhanh), `IOException` (lỗi đọc ghi).
- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- File và thư mục: `Files` (mọi việc với file: đọc, ghi, chép, xóa), `Path` (đường dẫn tới một file).
- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `LocalTime` (giờ trong ngày), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `List` (danh sách có thứ tự), `Set` (tập hợp không trùng).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).
- Nén: `ZipException` (file zip hỏng), `ZipFile` (mở file zip để đọc).
- Đọc Excel: `Cell` (một ô), `ReadableWorkbook` (file Excel đã mở), `ReadingOptions` (cách đọc), `Row` (một dòng), `Sheet` (một trang tính), `SheetVisibility` (trang hiện hay ẩn).

**Dùng của dự án:** [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 33
public final class ExcelFile {
```

- **Dòng 55.** `MOMENT`: đọc và viết ngày giờ theo mẫu.

### `ExcelFile.Taken`

Trang tính đã lấy.

- `sheet`: tên trang
- `skipped`: những trang khác cũng có dữ liệu mà không lấy

```java 40
public record Taken(String sheet, List<String> skipped) {}
```

- **Dòng 40.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `ExcelFile.is`

*Ai gọi: [`UploadService.receive`](nguon-khai-bao.md#uploadservicereceive), [`UploadService.receiveTables`](nguon-khai-bao.md#uploadservicereceivetables).*

```java 59
public static boolean is(byte[] start) {
    return start.length >= HEADER && ReadableWorkbook.isOOXMLZipHeader(start);
}
```

### `ExcelFile.isOld`

File .xls đời cũ, hoặc file .xlsx có đặt mật khẩu: cả hai đều mang dấu hiệu này.

*Ai gọi: [`UploadService.text`](nguon-khai-bao.md#uploadservicetext).*

```java 64
public static boolean isOld(byte[] start) {
    return start.length >= HEADER && ReadableWorkbook.isOLE2Header(start);
}
```

### `ExcelFile.SheetWork`

Việc phải làm với một trang tính.

```java 69
@FunctionalInterface
public interface SheetWork {
    void run(String sheet) throws IOException;
}
```

- **Dòng 69.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 70.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 71.** `run`. Ai gọi: [`ExcelFile.eachSheet`](#excelfileeachsheet).

### `ExcelFile.RowsWork`

```java 74
@FunctionalInterface
private interface RowsWork {
    void run(String sheet, Iterator<List<String>> rows) throws IOException;
}
```

- **Dòng 74.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 76.** `run`. Ai gọi: [`ExcelFile.read`](#excelfileread).

### `ExcelFile.toCsv`

Ghi trang tính đầu tiên có dữ liệu ra `csv`.

*Ai gọi: [`UploadService.convert`](nguon-khai-bao.md#uploadserviceconvert). Kiểm thử gọi thẳng: `ExcelFileTest`.*

```java 80
public static Taken toCsv(Path excel, Path csv) throws IOException {
    List<String> sheets = new ArrayList<>();
    read(excel, (sheet, rows) -> {
        if (sheets.isEmpty()) {
            write(rows, csv);
        }
        sheets.add(sheet);
    });
    return new Taken(sheets.getFirst(), List.copyOf(sheets.subList(1, sheets.size())));
}
```

- **Dòng 82.** [`ExcelFile.read`](#excelfileread): Đưa cho `work` từng trang tính có dữ liệu. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 88.** `getFirst` của `List`: phần tử đầu. `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `ExcelFile.eachSheet`

Ghi lần lượt từng trang tính có dữ liệu ra `csv`, trang sau đè trang trước, mỗi trang xong thì gọi `work`.

*Ai gọi: [`UploadService.receiveTables`](nguon-khai-bao.md#uploadservicereceivetables). Kiểm thử gọi thẳng: `ExcelFileTest`.*

```java 95
public static void eachSheet(Path excel, Path csv, SheetWork work) throws IOException {
    read(excel, (sheet, rows) -> {
        write(rows, csv);
        work.run(sheet);
    });
}
```

### `ExcelFile.read`

Đưa cho `work` từng trang tính có dữ liệu. Báo lỗi nếu không trang nào có.

*Ai gọi: [`ExcelFile.toCsv`](#excelfiletocsv), [`ExcelFile.eachSheet`](#excelfileeachsheet).*

```java 103
private static void read(Path excel, RowsWork work) throws IOException {
    checkSize(excel);
    boolean any = false;
    try (ReadableWorkbook book = new ReadableWorkbook(excel.toFile(), new ReadingOptions(true, true))) {
        for (Sheet sheet : book.getSheets()
                .filter(one -> one.getVisibility() == SheetVisibility.VISIBLE)
                .toList()) {
            try (Stream<Row> rows = sheet.openStream()) {
                Iterator<List<String>> filled = rows.map(ExcelFile::cells)
                        .filter(cells -> !cells.stream().allMatch(String::isEmpty))
                        .iterator();
                if (!filled.hasNext()) {
                    continue;
                }
                work.run(sheet.getName(), filled);
                any = true;
            }
        }
        if (!any) {
            throw bad("File Excel này không có dữ liệu");
        }
    } catch (DomainException e) {
        throw e;
    } catch (IOException | RuntimeException e) {
        // Thư viện ném nhiều loại lỗi khác nhau, nhưng với người dùng thì chúng chỉ có một nghĩa.
        throw bad("Không đọc được file này như một file Excel. Hãy mở nó trong Excel, lưu lại thành file "
                + ".xlsx mới rồi tải lên lần nữa");
    }
}
```

- **Dòng 106.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 108.** `one.getVisibility() == SheetVisibility.VISIBLE`: Trang ẩn thường là dữ liệu phụ. Người dùng nhìn không thấy thì không nhập. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 109.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 112.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 115.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 124.** `catch (DomainException e)`: Lỗi của chính mình đã viết cho người dùng đọc, đưa ra nguyên vẹn. Lỗi của thư viện mới phải dịch. `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `ExcelFile.checkSize`

*Ai gọi: [`ExcelFile.read`](#excelfileread).*

```java 133
private static void checkSize(Path excel) throws IOException {
    try (ZipFile zip = new ZipFile(excel.toFile())) {
        if (zip.stream().mapToLong(entry -> Math.max(0, entry.getSize())).sum() > LARGEST) {
            throw bad("File Excel này quá lớn. Hãy lưu nó thành file 'CSV UTF-8' rồi tải lên");
        }
    } catch (ZipException e) {
        throw bad("File Excel này bị hỏng, có thể do tải về chưa hết");
    }
}
```

- **Dòng 135.** `sum` của `LongStream`: cộng tất cả. `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được. `max` của `Math`: lấy số lớn hơn.

### `ExcelFile.write`

*Ai gọi: [`ExcelFile.toCsv`](#excelfiletocsv), [`ExcelFile.eachSheet`](#excelfileeachsheet).*

```java 143
private static void write(Iterator<List<String>> rows, Path csv) throws IOException {
    List<List<String>> first = new ArrayList<>();
    while (first.size() < LOOKED_AT && rows.hasNext()) {
        first.add(rows.next());
    }
    int widest = first.stream().mapToInt(ExcelFile::filled).max().orElseThrow();
    // Dòng tên cột là dòng đầu tiên kín ít nhất một nửa bảng; những dòng trên nó là tiêu đề.
    while (filled(first.getFirst()) * 2 < widest) {
        first.removeFirst();
    }
    Set<Integer> used = new HashSet<>();
    for (List<String> row : first) {
        IntStream.range(0, row.size()).filter(i -> !row.get(i).isEmpty()).forEach(used::add);
    }
    List<Integer> columns = used.stream().sorted().toList();
    try (BufferedWriter out = Files.newBufferedWriter(csv)) {
        for (List<String> row : first) {
            out.write(line(row, columns));
        }
        while (rows.hasNext()) {
            out.write(line(rows.next(), columns));
        }
    }
}
```

- **Dòng 148.** `mapToInt` của `Stream`: đổi từng phần tử thành số nguyên.
- **Dòng 150.** `while (filled(first.getFirst()) * 2 < widest) {`: Nhiều bảng có dòng "BÁO CÁO THÁNG 3" ở trên cùng, chỉ một ô có chữ. Dòng tên cột là dòng đầu tiên kín ít nhất nửa bảng.
- **Dòng 155.** `forEach(used::add)`: Ghi lại những cột thật sự có dữ liệu, bỏ cột trống ở lề trái. `range` của `IntStream`: dãy số từ đầu tới trước số cuối.
- **Dòng 157.** `sorted` của `Stream`: sắp thứ tự.
- **Dòng 160.** [`ExcelFile.line`](#excelfileline): Ô nằm ngoài các cột đã thấy thì ghi thêm vào cuối, để dòng đó bị báo lệch cột thay vì mất ô mà không ai biết.

### `ExcelFile.line`

Ô nằm ngoài các cột đã thấy thì ghi thêm vào cuối, để dòng đó bị báo lệch cột thay vì mất ô mà không ai biết.

*Ai gọi: [`ExcelFile.write`](#excelfilewrite).*

```java 169
private static String line(List<String> row, List<Integer> columns) {
    List<String> cells = new ArrayList<>(
            columns.stream().map(i -> i < row.size() ? row.get(i) : "").toList());
    IntStream.range(0, row.size())
            .filter(i -> !row.get(i).isEmpty() && Collections.binarySearch(columns, i) < 0)
            .forEach(i -> cells.add(row.get(i)));
    return String.join(",", cells.stream().map(ExcelFile::quoted).toList()) + "\n";
}
```

- **Dòng 175.** `join` của `String`: nối nhiều chuỗi, có dấu ngăn cách.

### `ExcelFile.quoted`

*Ai gọi: [`ExcelFile.line`](#excelfileline).*

```java 178
private static String quoted(String cell) {
    return cell.chars().anyMatch(c -> c == ',' || c == '"' || c == '\n' || c == '\r')
            ? '"' + cell.replace("\"", "\"\"") + '"'
            : cell;
}
```

### `ExcelFile.filled`

*Ai gọi: [`ExcelFile.write`](#excelfilewrite).*

```java 184
private static int filled(List<String> row) {
    return (int) row.stream().filter(cell -> !cell.isEmpty()).count();
}
```

- **Dòng 185.** `count` của `Stream`: đếm.

### `ExcelFile.cells`

*Ai gọi: [`ExcelFile.read`](#excelfileread).*

```java 188
private static List<String> cells(Row row) {
    return IntStream.range(0, row.getCellCount())
            .mapToObj(i -> row.getOptionalCell(i).map(ExcelFile::text).orElse(""))
            .toList();
}
```

- **Dòng 190.** `mapToObj` của `IntStream`: đổi từng số thành một đối tượng. `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này. `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có. [`ExcelFile.text`](#excelfiletext): Giá trị thật của ô, không phải chữ đang hiện: số tiền hiện là 15.000.000 đ thì lấy 15000000.

### `ExcelFile.text`

Giá trị thật của ô, không phải chữ đang hiện: số tiền hiện là 15.000.000 đ thì lấy 15000000.

*Ai gọi: [`ExcelFile.cells`](#excelfilecells).*

```java 195
private static String text(Cell cell) {
    return switch (cell.getValue()) {
        case BigDecimal number when isDate(cell.getDataFormatString()) -> moment(cell.asDate(), number);
        case BigDecimal number ->
            number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString();
        case Boolean flag -> flag.toString();
        case String text -> text.strip();
        case null, default -> "";
    };
}
```

- **Dòng 199.** `number.stripTrailingZeros().toPlainString()`: `15.00` thành `15`. `toPlainString` để không ra dạng `1.5E+1`.

### `ExcelFile.isDate`

*Ai gọi: [`ExcelFile.text`](#excelfiletext).*

```java 206
private static boolean isDate(String format) {
    return format != null
            && DATE_PARTS.matcher(DECORATION.matcher(format).replaceAll("")).find();
}
```

- **Dòng 208.** `find` của `Matcher`: tìm chỗ khớp kế tiếp. `matcher` của `Pattern`: áp mẫu lên một đoạn chữ.

### `ExcelFile.moment`

*Ai gọi: [`ExcelFile.text`](#excelfiletext).*

```java 211
private static String moment(LocalDateTime moment, BigDecimal days) {
    if (days.compareTo(BigDecimal.ONE) < 0) {
        return moment.toLocalTime().toString();
    }
    return moment.toLocalTime().equals(LocalTime.MIDNIGHT)
            ? moment.toLocalDate().toString()
            : MOMENT.format(moment);
}
```

- **Dòng 212.** `if (days.compareTo(BigDecimal.ONE) < 0) {`: Excel đếm ngày từ năm 1900. Nhỏ hơn 1 nghĩa là chỉ có giờ, không có ngày.

### `ExcelFile.HEADER`

```java 43
private static final int HEADER = 8;
```

- **Dòng 43.** `static final`: hằng số, cả lớp dùng chung một giá trị.

### `ExcelFile.LOOKED_AT`

```java 45
private static final int LOOKED_AT = 20;
```

### `ExcelFile.LARGEST`

```java 47
private static final long LARGEST = 1L << 30;
```

- **Dòng 47.** `private static final long LARGEST = 1L << 30;`: 1 GB. Chặn *zip bomb*: file nén vài chục KB bung ra thành hàng trăm GB để làm sập máy chủ. `<<`, `>>`, `>>>`: dịch các bit sang trái hoặc phải.

### `ExcelFile.DECORATION`

```java 52
private static final Pattern DECORATION = Pattern.compile("\"[^\"]*\"|\\[[^\\]]*\\]|\\\\.");
```

- **Dòng 52.** `private static final Pattern DECORATION`: Excel không có kiểu ngày riêng: ngày là một con số cộng với kiểu hiển thị `dd/mm/yyyy`. Phải nhìn kiểu hiển thị mới biết. Nhưng `"đồng"` có chữ d mà không phải ngày, nên bỏ phần trang trí trước. `compile` của `Pattern`: biên dịch mẫu một lần để dùng lại nhiều lần.

### `ExcelFile.DATE_PARTS`

```java 54
private static final Pattern DATE_PARTS = Pattern.compile("[ymdhs]", Pattern.CASE_INSENSITIVE);
```

### `ExcelFile.MOMENT`

```java 55
private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
```

### `ExcelFile.ExcelFile`

```java 57
private ExcelFile() {}
```

## `Format.java`

*Record, 156 dòng, `ingest/format/Format.java`.*

Cách viết dữ liệu trong một file hoặc trong một tin Kafka.

"File này viết theo kiểu nào": CSV hay JSON, bảng mã gì, ngăn cột bằng gì.

- `delimiter`: dấu ngăn cột của CSV, có thể dài hơn một chữ
- `quotes`: ô của CSV có thể nằm trong ngoặc kép
- `header`: dòng đầu của CSV là tên cột
- `columns`: tên cột khi CSV không có dòng tên cột; để trống thì là "cột 1", "cột 2"…

**Mượn từ thư viện**

- Đọc ghi dòng byte: `ByteArrayInputStream` (đọc từ một mảng byte như đọc file), `InputStream` (dòng byte để đọc).
- Vùng byte: `ByteBuffer` (một mảng byte kèm vị trí đang đọc ghi), `CharBuffer` (một mảng chữ kèm vị trí đang đọc ghi).
- Bảng mã chữ: `Charset` (một bảng mã, như UTF-8), `StandardCharsets` (các bảng mã luôn có sẵn).
- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự), `Locale` (ngôn ngữ và vùng), `Objects` (so sánh, kiểm null an toàn).
- Mẫu chữ: `Pattern` (mẫu chữ đã biên dịch).
- Xử lý theo dòng: `IntStream` (dòng số nguyên), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 30
public record Format(
        Kind kind, String charset, String delimiter, boolean quotes, boolean header, List<String> columns) {
```

### `Format.Kind`

Dạng của file.

```java 33
public enum Kind {
    CSV,
    JSON
}
```

- **Dòng 33.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `Format (tạo)`

*Ai gọi: [`Format`](#formatjava), [`Format.parse`](#formatparse), [`Format.guess`](#formatguess), [`ErrorFile`](nap.md#errorfilejava). Kiểm thử gọi thẳng: `HdfsSourceTest`, `FormatTest`, `LiveImportsTest`, `Sheets` và 2 lớp khác.*

```java 41
public Format {
    charset = charset == null || charset.isBlank() ? StandardCharsets.UTF_8.name() : charset.strip();
    delimiter = delimiter == null || delimiter.isEmpty() ? "," : delimiter;
    columns = columns == null
            ? List.of()
            : columns.stream().map(String::strip).toList();
}
```

- **Dòng 43.** `delimiter == null || delimiter.isEmpty() ? "," : delimiter`: Hàm tạo gọn của `record`: sửa giá trị trước khi cất. Từ đây không ai phải hỏi "nếu null thì sao" nữa.
- **Dòng 45.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `Format.validate`

*Ai gọi: [`FileSource.validate`](noi-nguon.md#filesourcevalidate), [`HdfsSource.validate`](noi-nguon.md#hdfssourcevalidate), [`KafkaSource.validate`](noi-nguon.md#kafkasourcevalidate). Kiểm thử gọi thẳng: `FormatTest`.*

```java 49
public void validate() {
    check(kind != null, "Chưa chọn định dạng CSV hay JSON");
    charset(charset);
    check(
            delimiter.length() <= 10 && delimiter.chars().noneMatch(c -> c == '\n' || c == '\r' || c == '"'),
            "Dấu ngăn cột không hợp lệ");
    check(columns.stream().noneMatch(String::isEmpty), "Có tên cột bị trống");
    check(new HashSet<>(columns).size() == columns.size(), "Có hai cột cùng tên");
}
```

- **Dòng 50.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 55.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `Format.read`

Đọc các dòng từ sau dòng thứ `from` tới hết dòng thứ `to`.

- `size`: kích thước file, để biết đã đọc được bao nhiêu phần

*Ai gọi: [`FileSource.open`](noi-nguon.md#filesourceopen), [`HdfsSource.Reader.start`](noi-nguon.md#hdfssourcereaderstart), [`Format.parse`](#formatparse), [`ErrorFile.read`](nap.md#errorfileread). Kiểm thử gọi thẳng: `FormatTest`, `FileTablesTest`.*

```java 64
public RowReader read(InputStream in, long size, long from, long to) {
    TextInput text = new TextInput(in, size, charset(charset));
    try {
        return kind == Kind.CSV ? new CsvReader(text, this, from, to) : new JsonReader(text, from, to);
    } catch (RuntimeException e) {
        text.close();
        throw e;
    }
}
```

- **Dòng 69.** `text.close();`: Tạo bộ đọc hỏng giữa chừng thì phải đóng file, vì bên gọi chưa nhận được gì để đóng.

### `Format.parse`

Đọc một tin chỉ gồm một dòng.

Một tin Kafka là một dòng, không có dòng tên cột. Tạo một [`Format`](#formatjava) giống hệt nhưng `header = false`.

*Ai gọi: [`KafkaSource.Reader.row`](noi-nguon.md#kafkasourcereaderrow). Kiểm thử gọi thẳng: `FormatTest`.*

```java 75
public SourceRow parse(String place, byte[] content) {
    if (kind == Kind.JSON) {
        return JsonReader.parse(place, new String(content, charset(charset)));
    }
    Format plain = new Format(kind, charset, delimiter, quotes, false, columns);
    try (RowReader reader = plain.read(new ByteArrayInputStream(content), content.length, 0, 1)) {
        SourceRow sourceRow = reader.next();
        return sourceRow == null
                ? SourceRow.broken(place, "", "Tin trống")
                : new SourceRow(place, sourceRow.values(), sourceRow.problem());
    } catch (DomainException e) {
        return SourceRow.broken(place, new String(content, charset(charset)), e.getMessage());
    }
}
```

- **Dòng 80.** [`Format.read`](#formatread): Đọc các dòng từ sau dòng thứ `from` tới hết dòng thứ `to`.
- **Dòng 81.** [`RowReader.next`](#rowreaderjava): Dòng kế tiếp.

### `Format.isText`

Chữ thì không có byte 0, trừ khi viết bằng UTF-16. PDF là ngoại lệ: phần đầu của nó có khi toàn chữ.

*Ai gọi: [`UploadService.text`](nguon-khai-bao.md#uploadservicetext).*

```java 91
public static boolean isText(byte[] start) {
    String charset = charset(start);
    if (charset.startsWith("UTF-16") || gzip(start)) {
        return true;
    }
    boolean pdf = new String(start, 0, Math.min(5, start.length), StandardCharsets.US_ASCII).equals("%PDF-");
    return !pdf && IntStream.range(0, start.length).allMatch(i -> start[i] != 0);
}
```

- **Dòng 97.** File ảnh, file nén gần như chắc chắn có byte 0. Văn bản thì không.

### `Format.gzip`

*Ai gọi: [`Format.isText`](#formatistext), [`Format.charset`](#formatcharset).*

```java 100
private static boolean gzip(byte[] start) {
    return start.length > 1 && start[0] == 0x1f && (start[1] & 0xff) == 0x8b;
}
```

### `Format.guess`

Đoán cách viết của một file từ tên và phần đầu của nó. Người dùng xem thử rồi sửa lại được.

*Ai gọi: [`UploadService.text`](nguon-khai-bao.md#uploadservicetext).*

```java 105
public static Format guess(String name, byte[] start) {
    boolean json = name.toLowerCase(Locale.ROOT).matches(".*\\.(json|jsonl|ndjson)(\\.gz)?");
    String charset = charset(start);
    if (json) {
        return new Format(Kind.JSON, charset, null, false, false, null);
    }
    String first = "";
    try (TextInput in = new TextInput(new ByteArrayInputStream(start), start.length, charset(charset))) {
        first = Objects.requireNonNullElse(in.nextLine(), "");
    } catch (DomainException e) {
        // Không đọc nổi dòng đầu thì cứ coi là dấu phẩy, lúc xem thử người dùng sẽ thấy lỗi.
    }
    String line = first;
    String delimiter = Stream.of(",", ";", "\t", "|")
            .max(Comparator.comparingInt(mark -> line.split(Pattern.quote(mark), -1).length))
            .orElseThrow();
    return new Format(Kind.CSV, charset, delimiter, true, true, null);
}
```

- **Dòng 106.** `matches` của `String`: cả chuỗi có đúng mẫu không. `toLowerCase` của `String`: đổi về chữ thường.
- **Dòng 113.** [`TextInput.nextLine`](#textinputnextline): Một dòng, không gồm dấu xuống dòng.
- **Dòng 118.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 119.** Thử bốn dấu ngăn, dấu nào cắt dòng đầu ra nhiều mảnh nhất thì chọn. `Pattern.quote` vì `|` có nghĩa riêng trong biểu thức chính quy. `max` của `Stream`: lấy phần tử lớn nhất. `comparingInt` của `Comparator`: sắp theo một số nguyên của phần tử. `split` của `String`: cắt chuỗi tại dấu ngăn cách. `quote` của `Pattern`: coi các ký tự đặc biệt như chữ thường.
- **Dòng 120.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `Format.charset`

*Ai gọi: [`Format.isText`](#formatistext), [`Format.guess`](#formatguess).*

```java 124
private static String charset(byte[] start) {
    if (start.length > 1 && (start[0] & 0xff) == 0xff && (start[1] & 0xff) == 0xfe) {
        return "UTF-16LE";
    }
    if (start.length > 1 && (start[0] & 0xff) == 0xfe && (start[1] & 0xff) == 0xff) {
        return "UTF-16BE";
    }
    if (gzip(start)) {
        return StandardCharsets.UTF_8.name();
    }
    // Phần đầu có thể bị cắt giữa một chữ, nên chỉ tính là sai khi lỗi nằm trước ba byte cuối.
    ByteBuffer bytes = ByteBuffer.wrap(start);
    boolean wrong = StandardCharsets.UTF_8
                    .newDecoder()
                    .decode(bytes, CharBuffer.allocate(start.length), true)
                    .isError()
            && bytes.remaining() > 3;
    return wrong ? "windows-1258" : StandardCharsets.UTF_8.name();
}
```

- **Dòng 135.** `wrap` của `ByteBuffer`: nhìn mảng byte như một vùng đọc ghi có vị trí.
- **Dòng 141.** Không phải UTF-8 thì đoán là bảng mã tiếng Việt cũ của Windows, hay gặp ở file từ phần mềm kế toán đời trước.

### `Format.charset (2)`

*Ai gọi: [`KafkaSource.Reader.row`](noi-nguon.md#kafkasourcereaderrow), [`Format.validate`](#formatvalidate), [`Format.read`](#formatread), [`Format.parse`](#formatparse), [`Format.guess`](#formatguess). Kiểm thử gọi thẳng: `FormatTest`.*

```java 144
public static Charset charset(String name) {
    try {
        return Charset.forName(name);
    } catch (IllegalArgumentException e) {
        throw bad("Không có bảng mã tên '%s'", name);
    }
}
```

### `Format.rows`

Số dòng đã qua, viết trong chỗ đánh dấu.

*Ai gọi: [`FileSource.open`](noi-nguon.md#filesourceopen). Kiểm thử gọi thẳng: `FormatTest`.*

```java 153
public static long rows(String position, long otherwise) {
    return position == null ? otherwise : Long.parseLong(position);
}
```

### `Format.OWN_CSV`

```java 39
public static final Format OWN_CSV = new Format(Kind.CSV, null, ",", true, true, null);
```

## `JsonReader.java`

*Lớp, 115 dòng, `ingest/format/JsonReader.java`.*

Đọc file JSON: một danh sách các đối tượng, hoặc mỗi dòng một đối tượng. Đối tượng nằm trong đối tượng thì thành các cột có dấu chấm, ví dụ `địa_chỉ.tỉnh`. Chỗ đang đọc là số đối tượng đã qua.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- JSON (Jackson): `JacksonException` (JSON hỏng hoặc sai kiểu), `DeserializationFeature` (lựa chọn khi đọc JSON), `MappingIterator` (đọc dần từng phần tử trong mảng JSON lớn), `JsonMapper` (đọc và viết JSON).

### Khai báo

```java 17
final class JsonReader implements RowReader {
    /** Số có phần lẻ được giữ đúng từng chữ số. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private final TextInput in;
    private final long to;
    /** Null nếu file viết kiểu mỗi dòng một đối tượng. */
    private final MappingIterator<Object> list;

    private long count;
```

- **Dòng 17.** `implements`: [`RowReader`](#rowreaderjava) (Đang đọc một nguồn).
- **Dòng 19.** `builder` của `JsonMapper`: tạo bộ đọc viết JSON với các lựa chọn riêng.
- **Dòng 20.** `enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)`: `0.1` đọc thành `double` là 0.1000000000000000055. Tiền bạc cần đúng từng chữ số.
- **Dòng 23.** `in`: [`TextInput`](#textinputjava). Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm.

### `JsonReader (tạo)`

*Ai gọi: [`Format.read`](#formatread).*

```java 30
JsonReader(TextInput in, long from, long to) {
    this.in = in;
    this.to = to;
    while (Character.isWhitespace(in.peek())) {
        in.next();
    }
    list = in.peek() == '[' ? JSON.readerFor(Object.class).readValues(in.rest()) : null;
    while (count < from && read() != null) {
        count++;
    }
}
```

- **Dòng 33.** [`TextInput.peek`](#textinputpeek): Chữ sắp đọc, -1 là hết file.
- **Dòng 36.** Bắt đầu bằng `[` là một danh sách lớn. Đọc **từng phần tử**, không nạp cả danh sách.

### `JsonReader.columns`

*Làm theo lời hứa của [`RowReader.columns`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.start`](noi-nguon.md#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread). Kiểm thử gọi thẳng: `HdfsSourceTest`.*

```java 42
@Override
public List<String> columns() {
    return null;
}
```

- **Dòng 42.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `JsonReader.next`

*Làm theo lời hứa của [`RowReader.next`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác. Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 47
@Override
public SourceRow next() {
    SourceRow sourceRow = count >= to ? null : read();
    if (sourceRow != null) {
        count++;
    }
    return sourceRow;
}
```

### `JsonReader.read`

*Ai gọi: [`JsonReader`](#jsonreader-tạo), [`JsonReader.next`](#jsonreadernext).*

```java 56
private SourceRow read() {
    if (list != null) {
        try {
            return list.hasNextValue() ? row("" + (count + 1), list.nextValue()) : null;
        } catch (JacksonException e) {
            throw bad("File JSON hỏng ở phần tử thứ %d: %s", count + 1, e.getOriginalMessage());
        }
    }
    long line = in.line();
    String text = in.nextLine();
    while (text != null && text.isBlank()) {
        line = in.line();
        text = in.nextLine();
    }
    return text == null ? null : parse("" + line, text);
}
```

- **Dòng 61.** `throw bad("File JSON hỏng ở phần tử thứ %d: %s"`: Danh sách hỏng giữa chừng thì không biết phần tử kế bắt đầu ở đâu, nên phải dừng. Kiểu mỗi dòng một đối tượng thì chỉ bỏ dòng hỏng.
- **Dòng 65.** [`TextInput.nextLine`](#textinputnextline): Một dòng, không gồm dấu xuống dòng.

### `JsonReader.parse`

*Ai gọi: [`Format.parse`](#formatparse), [`JsonReader.read`](#jsonreaderread).*

```java 73
static SourceRow parse(String place, String text) {
    try {
        return row(place, JSON.readValue(text, Object.class));
    } catch (JacksonException e) {
        return SourceRow.broken(
                place, text, "Không phải một đối tượng JSON viết trọn trong một dòng: " + e.getOriginalMessage());
    }
}
```

- **Dòng 75.** `readValue` của `ObjectMapper`: đọc JSON thành đối tượng Java.

### `JsonReader.row`

*Ai gọi: [`JsonReader.read`](#jsonreaderread), [`JsonReader.parse`](#jsonreaderparse).*

```java 82
private static SourceRow row(String place, Object content) {
    if (!(content instanceof Map<?, ?> object)) {
        return SourceRow.broken(place, "" + content, "Không phải một đối tượng JSON");
    }
    Map<String, Object> values = new LinkedHashMap<>();
    flatten("", object, values);
    return SourceRow.of(place, values);
}
```

- **Dòng 83.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `JsonReader.flatten`

*Ai gọi: [`JsonReader.row`](#jsonreaderrow).*

```java 91
private static void flatten(String prefix, Map<?, ?> object, Map<String, Object> out) {
    object.forEach((key, value) -> {
        if (value instanceof Map<?, ?> inner) {
            flatten(prefix + key + ".", inner, out);
        } else {
            out.put(prefix + key, value);
        }
    });
}
```

- **Dòng 92.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị.
- **Dòng 94.** `flatten(prefix + key + ".", inner, out)`: Đệ quy: `{"địa_chỉ": {"tỉnh": "Huế"}}` thành cột `địa_chỉ.tỉnh`.

### `JsonReader.position`

*Làm theo lời hứa của [`RowReader.position`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `DatabaseSourceTest`, `HdfsSourceTest`, `FormatTest`.*

```java 101
@Override
public String position() {
    return "" + count;
}
```

### `JsonReader.percent`

*Làm theo lời hứa của [`RowReader.percent`](#rowreaderpercent). Ai gọi: [`HdfsSource.Reader.percent`](noi-nguon.md#hdfssourcereaderpercent), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `FormatTest`.*

```java 106
@Override
public int percent() {
    return in.percent();
}
```

### `JsonReader.close`

*Làm theo lời hứa của [`RowReader.close`](#rowreaderjava). Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`HdfsSource.Reader.close`](noi-nguon.md#hdfssourcereaderclose).*

```java 111
@Override
public void close() {
    in.close();
}
```

## `RowReader.java`

*Interface, 29 dòng, `ingest/format/RowReader.java`.*

Đang đọc một nguồn. Chỉ một luồng dùng.

Hình dạng chung của mọi nguồn khi đang đọc: gọi `next()` tới khi được `null`. File, cơ sở dữ liệu, Kafka hay đồ thị khác đều trông như nhau với phần còn lại của module.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 6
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

- **Dòng 6.** `extends`: `AutoCloseable`.
- **Dòng 8.** `columns`. Người làm: [`DatabaseReader.columns`](noi-nguon.md#databasereadercolumns), [`GraphSource.Reader.columns`](noi-nguon.md#graphsourcereadercolumns), [`HdfsSource.Reader.columns`](noi-nguon.md#hdfssourcereadercolumns), [`KafkaSource.Reader.columns`](noi-nguon.md#kafkasourcereadercolumns), [`CsvReader.columns`](#csvreadercolumns) và 1 lớp khác. Ai gọi: [`HdfsSource.Reader.start`](noi-nguon.md#hdfssourcereaderstart), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Importer.Run.pass`](nap.md#importerrunpass), [`FileProfile.read`](tu-bang.md#fileprofileread).
- **Dòng 11.** `next`. Người làm: [`DatabaseReader.next`](noi-nguon.md#databasereadernext), [`GraphSource.Reader.next`](noi-nguon.md#graphsourcereadernext), [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`KafkaSource.Reader.next`](noi-nguon.md#kafkasourcereadernext), [`CsvReader.next`](#csvreadernext) và 1 lớp khác. Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`DatasourceService.preview`](nguon-khai-bao.md#datasourceservicepreview-3), [`ExportService.write`](ra-ngoai.md#exportservicewrite), [`Format.parse`](#formatparse), [`ErrorFile.read`](nap.md#errorfileread), [`Importer.take`](nap.md#importertake) và 1 chỗ khác.
- **Dòng 17.** `String position();`: Chuỗi này là chìa khóa của "chạy tiếp từ chỗ dở". Mỗi loại nguồn tự nghĩ cách viết: CSV là số dòng, Kafka là số thứ tự tin. `position`. Người làm: [`DatabaseReader.position`](noi-nguon.md#databasereaderposition), [`GraphSource.Reader.position`](noi-nguon.md#graphsourcereaderposition), [`HdfsSource.Reader.position`](noi-nguon.md#hdfssourcereaderposition), [`KafkaSource.Reader.position`](noi-nguon.md#kafkasourcereaderposition), [`CsvReader.position`](#csvreaderposition) và 1 lớp khác. Ai gọi: [`HdfsSource.Reader.next`](noi-nguon.md#hdfssourcereadernext), [`Importer.Run.pass`](nap.md#importerrunpass).

### `RowReader.percent`

Đã đọc được khoảng bao nhiêu phần trăm, hoặc -1 nếu không biết.

*Người làm thật: [`HdfsSource.Reader.percent`](noi-nguon.md#hdfssourcereaderpercent), [`KafkaSource.Reader.percent`](noi-nguon.md#kafkasourcereaderpercent), [`CsvReader.percent`](#csvreaderpercent), [`JsonReader.percent`](#jsonreaderpercent). Ai gọi: [`HdfsSource.Reader.percent`](noi-nguon.md#hdfssourcereaderpercent), [`Importer.Run.pass`](nap.md#importerrunpass). Kiểm thử gọi thẳng: `FormatTest`.*

```java 20
default int percent() {
    return -1;
}
```

### `RowReader.written`

Mọi dòng đã trả về đều đã được ghi xong.

Kafka cần biết để báo với máy chủ Kafka rằng tin đã xử lý xong. Nguồn khác không cần, nên có sẵn bản không làm gì.

*Người làm thật: [`KafkaSource.Reader.written`](noi-nguon.md#kafkasourcereaderwritten). Ai gọi: [`Importer.Run.pass`](nap.md#importerrunpass).*

```java 25
default void written() {}
```

### `RowReader.close`

```java 27
@Override
void close();
```

- **Dòng 27.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

## `SourceRow.java`

*Record, 40 dòng, `ingest/format/SourceRow.java`.*

Một dòng đọc được từ nguồn.

- `place`: dòng này nằm ở đâu, viết cho người đọc; đọc lại nguồn thì vẫn ra đúng chỗ đó
- `values`: tên cột → giá trị
- `problem`: vì sao không đọc được dòng này, null là đọc được

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- JSON (Jackson): `JsonMapper` (đọc và viết JSON).

**Dùng của dự án:** [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 16
public record SourceRow(String place, Map<String, Object> values, String problem) {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    /** Tên cột giữ nguyên nội dung của một dòng không tách ra được. */
    public static final String RAW = "~nội dung";
```

- **Dòng 17.** Tạo `JsonMapper` rất tốn, dùng thì an toàn với nhiều luồng. Vì vậy tạo một lần, dùng chung.

### `SourceRow.of`

*Ai gọi: [`DatabaseReader.next`](noi-nguon.md#databasereadernext), [`GraphSource.Reader.row`](noi-nguon.md#graphsourcereaderrow), [`KafkaSource.Reader.row`](noi-nguon.md#kafkasourcereaderrow), [`JsonReader.row`](#jsonreaderrow). Kiểm thử gọi thẳng: `FormatTest`, `SplitterTest`.*

```java 21
public static SourceRow of(String place, Map<String, Object> values) {
    return new SourceRow(place, values, null);
}
```

### `SourceRow.broken`

*Ai gọi: [`KafkaSource.Reader`](noi-nguon.md#kafkasourcereader-tạo), [`Format.parse`](#formatparse), [`JsonReader.parse`](#jsonreaderparse), [`JsonReader.row`](#jsonreaderrow).*

```java 25
public static SourceRow broken(String place, String raw, String problem) {
    return new SourceRow(place, Map.of(RAW, raw.length() <= 1000 ? raw : raw.substring(0, 1000) + "…"), problem);
}
```

- **Dòng 26.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `SourceRow.text`

Dạng chữ của một ô.

*Ai gọi: [`CsvWriter.cell`](#csvwritercell), [`ErrorFile.cells`](nap.md#errorfilecells), [`Mapping.value`](nap.md#mappingvalue), [`RowWriter.convert`](nap.md#rowwriterconvert-2), [`RowWriter.date`](nap.md#rowwriterdate), [`Splitter.values`](nap.md#splittervalues) và 2 chỗ khác.*

```java 30
public static String text(Object value) {
    return switch (value) {
        case String text -> text;
        case BigDecimal number -> number.toPlainString();
        case Double number -> BigDecimal.valueOf(number).toPlainString();
        case List<?> list -> JSON.writeValueAsString(list);
        case Map<?, ?> map -> JSON.writeValueAsString(map);
        default -> String.valueOf(Values.show(value));
    };
}
```

- **Dòng 33.** `case BigDecimal number -> number.toPlainString();`: `toString()` của số lớn ra `1.5E+7`. Người dùng cần thấy `15000000`.
- **Dòng 35.** `writeValueAsString` của `ObjectMapper`: viết đối tượng Java thành JSON.
- **Dòng 37.** [`Values.show`](../schema/kieu.md#valuesshow): Dạng trả ra JSON.

## `TextInput.java`

*Lớp, 200 dòng, `ingest/format/TextInput.java`.*

Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm. File nén gzip thì tự giải nén.

Đọc từng ký tự, có thể nhìn trước mà chưa lấy (`peek`). Mọi bộ đọc văn bản đều xây trên khả năng nhìn trước này.

**Mượn từ thư viện**

- Đọc ghi dòng byte: `BufferedInputStream` (đọc từng cục lớn cho nhanh), `FilterInputStream` (bọc một dòng đọc để thêm việc), `IOException` (lỗi đọc ghi), `InputStream` (dòng byte để đọc), `InputStreamReader` (đổi byte đọc được thành chữ), `Reader` (dòng chữ để đọc).
- Bảng mã chữ: `CharacterCodingException` (byte không hợp với bảng mã), `Charset` (một bảng mã, như UTF-8), `CodingErrorAction` (gặp byte lạ thì báo lỗi hay thay thế).
- Nén: `GZIPInputStream` (đọc file .gz).

### Khai báo

```java 18
public final class TextInput implements AutoCloseable {
    /** Một ô hay một dòng dài hơn thế này gần như chắc chắn là file sai định dạng. */
    public static final int LONGEST = 1_000_000;
```

- **Dòng 18.** `implements`: `AutoCloseable`.
- **Dòng 50.** `charset`: một bảng mã, như UTF-8.
- **Dòng 51.** `reader`: dòng chữ để đọc.

### `TextInput.Counting`

Lớp bọc đếm byte đi qua. Mẫu *Decorator*: bên ngoài vẫn là một `InputStream` bình thường.

```java 22
private static final class Counting extends FilterInputStream {
    private long count;
```

- **Dòng 22.** `extends FilterInputStream`: thừa hưởng từ thư viện: bọc một dòng đọc để thêm việc.

### `TextInput.Counting (tạo)`

*Ai gọi: [`TextInput`](#textinput-tạo).*

```java 25
Counting(InputStream in) {
    super(in);
}
```

### `TextInput.Counting.read`

*Ai gọi: thư viện, qua `FilterInputStream.read`.*

```java 29
@Override
public int read() throws IOException {
    int value = super.read();
    if (value >= 0) {
        count++;
    }
    return value;
}
```

- **Dòng 29.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `TextInput.Counting.read (2)`

*Ai gọi: thư viện, qua `FilterInputStream.read`.*

```java 38
@Override
public int read(byte[] buffer, int offset, int length) throws IOException {
    int size = super.read(buffer, offset, length);
    if (size > 0) {
        count += size;
    }
    return size;
}
```

### `TextInput (tạo)`

- `size`: kích thước file, để biết đã đọc được bao nhiêu phần

*Ai gọi: [`Format.read`](#formatread), [`Format.guess`](#formatguess).*

```java 58
TextInput(InputStream in, long size, Charset charset) {
    this.counted = new Counting(in);
    this.size = size;
    this.charset = charset;
    try {
        BufferedInputStream start = new BufferedInputStream(counted, 1 << 16);
        start.mark(2);
        boolean gzip = start.read() == 0x1f && start.read() == 0x8b;
        start.reset();
        // Gặp byte sai bảng mã thì báo lỗi, chứ không lẳng lặng thay bằng dấu hỏi.
        reader = new InputStreamReader(
                gzip ? new GZIPInputStream(start, 1 << 16) : start,
                charset.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT));
    } catch (IOException e) {
        close();
        throw unreachable("Không đọc được file: %s", e.getMessage());
    }
    if (peek() == '\uFEFF') {
        at++;
    }
}
```

- **Dòng 64.** `start.mark(2);`: Đánh dấu, đọc thử hai byte, rồi `reset()` quay lại. Hai byte `1f 8b` là dấu hiệu file nén gzip.
- **Dòng 71.** `onMalformedInput(CodingErrorAction.REPORT)`: Mặc định Java thay byte sai bằng `�` và không nói gì. Tên tiếng Việt sẽ hỏng âm thầm. Ở đây báo lỗi.
- **Dòng 75.** [`DomainException.unreachable`](../shared/chung.md#domainexceptionunreachable): Một máy chủ khác mà mình cần đang không trả lời.
- **Dòng 77.** `if (peek() == '\uFEFF') {`: Bỏ dấu BOM mà Excel ghi ở đầu file. Không bỏ thì cột đầu tên là `\uFEFFid`, trông y như `id` mà không bằng.

### `TextInput.peek`

Chữ sắp đọc, -1 là hết file.

*Ai gọi: [`CsvReader.record`](#csvreaderrecord), [`CsvReader.cell`](#csvreadercell), [`JsonReader`](#jsonreader-tạo), [`TextInput`](#textinput-tạo), [`TextInput.next`](#textinputnext), [`TextInput.at`](#textinputat) và 2 chỗ khác.*

```java 83
int peek() {
    return at < end || fill(1) ? buffer[at] : -1;
}
```

- **Dòng 84.** `at < end || fill(1) ? buffer[at] : -1`: Còn trong bộ đệm thì lấy ngay. Hết mới đọc thêm từ file.

### `TextInput.next`

*Ai gọi: [`CsvReader.record`](#csvreaderrecord), [`CsvReader.cell`](#csvreadercell), [`JsonReader`](#jsonreader-tạo), [`TextInput.nextLine`](#textinputnextline).*

```java 87
int next() {
    int c = peek();
    if (c >= 0) {
        at++;
    }
    if (c == '\n') {
        line++;
    }
    return c;
}
```

### `TextInput.at`

Những chữ sắp đọc có đúng là `text` không.

*Ai gọi: [`CsvReader.record`](#csvreaderrecord), [`CsvReader.cell`](#csvreadercell).*

```java 99
boolean at(String text) {
    if (peek() != text.charAt(0)) {
        return false;
    }
    if (text.length() == 1) {
        return true;
    }
    if (end - at < text.length() && !fill(text.length())) {
        return false;
    }
    for (int i = 1; i < text.length(); i++) {
        if (buffer[at + i] != text.charAt(i)) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 100.** `if (peek() != text.charAt(0)) {`: Phần lớn lần hỏi dừng ở dòng này. Hàm được gọi cho **mỗi ký tự** của file nên đường thường gặp phải thật ngắn.

### `TextInput.skip`

*Ai gọi: [`CsvReader.record`](#csvreaderrecord).*

```java 117
void skip(int count) {
    at += count;
}
```

### `TextInput.nextLine`

Một dòng, không gồm dấu xuống dòng. Null là hết file.

*Ai gọi: [`Format.guess`](#formatguess), [`JsonReader.read`](#jsonreaderread).*

```java 122
String nextLine() {
    if (peek() < 0) {
        return null;
    }
    StringBuilder text = new StringBuilder();
    for (int c; (c = next()) >= 0 && c != '\n'; ) {
        if (text.length() == LONGEST) {
            throw bad("Dòng %d dài quá %,d chữ, file này có thể không đúng định dạng đã chọn", line, LONGEST);
        }
        text.append((char) c);
    }
    int last = text.length() - 1;
    if (last >= 0 && text.charAt(last) == '\r') {
        text.setLength(last);
    }
    return text.toString();
}
```

- **Dòng 123.** `if (peek() < 0) {`: Hết file.
- **Dòng 127.** `for (int c; (c = next()) >= 0 && c != '\n'; ) {`: Đọc từng chữ cho tới hết dòng hoặc hết file. Phần thứ ba của `for` để trống vì việc tiến lên đã nằm trong `next()`.
- **Dòng 128.** `if (text.length() == LONGEST) {`: File không có dấu xuống dòng nào thì "một dòng" là cả file. Dừng sớm để không hết bộ nhớ.
- **Dòng 134.** `text.charAt(last) == '\r'`: Windows xuống dòng bằng hai ký tự `\r\n`. Bỏ `\r` còn sót.

### `TextInput.line`

*Ai gọi: [`CsvReader`](#csvreader-tạo), [`CsvReader.record`](#csvreaderrecord), [`JsonReader.read`](#jsonreaderread).*

```java 140
long line() {
    return line;
}
```

### `TextInput.percent`

*Ai gọi: [`CsvReader.percent`](#csvreaderpercent), [`JsonReader.percent`](#jsonreaderpercent).*

```java 144
int percent() {
    return size <= 0 ? 0 : (int) Math.min(100, counted.count * 100 / size);
}
```

- **Dòng 145.** `counted.count * 100 / size`: Đếm byte **trước khi** giải nén, nên file `.gz` vẫn ra phần trăm đúng.

### `TextInput.rest`

Phần chưa đọc, cho trình đọc JSON.

*Ai gọi: [`JsonReader`](#jsonreader-tạo).*

```java 149
Reader rest() {
    return new Reader() {
        @Override
        public int read(char[] target, int offset, int length) {
            if (peek() < 0) {
                return -1;
            }
            int count = Math.min(length, end - at);
            System.arraycopy(buffer, at, target, offset, count);
            at += count;
            return count;
        }

        @Override
        public void close() {
            TextInput.this.close();
        }
    };
}
```

- **Dòng 157.** `arraycopy` của `System`: chép một khúc mảng sang mảng khác.

### `TextInput.fill`

Đọc thêm cho tới khi có ít nhất `wanted` chữ chờ sẵn. Trả về false nếu file không còn đủ.

*Ai gọi: [`TextInput.peek`](#textinputpeek), [`TextInput.at`](#textinputat).*

```java 170
private boolean fill(int wanted) {
    System.arraycopy(buffer, at, buffer, 0, end - at);
    end -= at;
    at = 0;
    try {
        while (end < wanted) {
            int size = reader.read(buffer, end, buffer.length - end);
            if (size < 0) {
                return false;
            }
            end += size;
        }
        return true;
    } catch (CharacterCodingException e) {
        throw bad(
                "Sau dòng %d có chữ không đọc được bằng bảng mã %s, hãy chọn đúng bảng mã của file",
                line, charset.name());
    } catch (IOException e) {
        throw unreachable("Đọc file bị gián đoạn: %s", e.getMessage());
    }
}
```

- **Dòng 171.** `System.arraycopy(buffer, at, buffer, 0, end - at);`: Dồn phần chưa đọc về đầu bộ đệm để có chỗ đọc tiếp.
- **Dòng 177.** `if (size < 0) {`: Thư viện trả -1 khi hết file.

### `TextInput.close`

*Ai gọi: [`CsvReader.close`](#csvreaderclose), [`Format.read`](#formatread), [`JsonReader.close`](#jsonreaderclose), [`TextInput`](#textinput-tạo), [`TextInput.rest`](#textinputrest).*

```java 192
@Override
public void close() {
    try {
        counted.close();
    } catch (IOException e) {
        // Đã đọc xong hoặc đã có lỗi khác, không còn gì để làm.
    }
}
```

### `TextInput.counted`

```java 48
private final Counting counted;
```

### `TextInput.size`

```java 49
private final long size;
```

### `TextInput.charset`

```java 50
private final Charset charset;
```

### `TextInput.reader`

```java 51
private final Reader reader;
```

### `TextInput.buffer`

```java 52
private char[] buffer = new char[1 << 16];
```

- **Dòng 52.** `new kiểu[n]`: tạo mảng `n` ô.

### `TextInput.at`

```java 53
private int at;
```

### `TextInput.end`

```java 54
private int end;
```

### `TextInput.line`

```java 55
private long line = 1;
```

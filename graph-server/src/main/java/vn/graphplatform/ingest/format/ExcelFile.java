package vn.graphplatform.ingest.format;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.ReadingOptions;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;
import org.dhatim.fastexcel.reader.SheetVisibility;
import vn.graphplatform.shared.error.DomainException;

/** Đổi file Excel (.xlsx) thành CSV ngay khi tải lên, nên mọi việc về sau chỉ gặp CSV. */
public final class ExcelFile {
    /**
     * Trang tính đã lấy.
     *
     * @param sheet tên trang
     * @param skipped những trang khác cũng có dữ liệu mà không lấy
     */
    public record Taken(String sheet, List<String> skipped) {}

    /** Thư viện xem ngần này byte đầu để nhận ra file. */
    private static final int HEADER = 8;
    /** Bảng hay có vài dòng tiêu đề lớn ở trên, nên tìm dòng tên cột trong ngần này dòng đầu. */
    private static final int LOOKED_AT = 20;
    /** File nén bung ra lớn hơn thế này thì không mở, để một file nhỏ cố ý làm hỏng không chiếm hết bộ nhớ. */
    private static final long LARGEST = 1L << 30;
    /**
     * Những phần của kiểu hiển thị không nói đó là ngày: chữ trong ngoặc kép, màu và ngôn ngữ trong ngoặc vuông, chữ
     * sau dấu gạch chéo ngược.
     */
    private static final Pattern DECORATION = Pattern.compile("\"[^\"]*\"|\\[[^\\]]*\\]|\\\\.");

    private static final Pattern DATE_PARTS = Pattern.compile("[ymdhs]", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ExcelFile() {}

    public static boolean is(byte[] start) {
        return start.length >= HEADER && ReadableWorkbook.isOOXMLZipHeader(start);
    }

    /** File .xls đời cũ, hoặc file .xlsx có đặt mật khẩu: cả hai đều mang dấu hiệu này. */
    public static boolean isOld(byte[] start) {
        return start.length >= HEADER && ReadableWorkbook.isOLE2Header(start);
    }

    /** Việc phải làm với một trang tính. */
    @FunctionalInterface
    public interface SheetWork {
        void run(String sheet) throws IOException;
    }

    @FunctionalInterface
    private interface RowsWork {
        void run(String sheet, Iterator<List<String>> rows) throws IOException;
    }

    /** Ghi trang tính đầu tiên có dữ liệu ra {@code csv}. */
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

    /**
     * Ghi lần lượt từng trang tính có dữ liệu ra {@code csv}, trang sau đè trang trước, mỗi trang xong thì gọi
     * {@code work}.
     */
    public static void eachSheet(Path excel, Path csv, SheetWork work) throws IOException {
        read(excel, (sheet, rows) -> {
            write(rows, csv);
            work.run(sheet);
        });
    }

    /** Đưa cho {@code work} từng trang tính có dữ liệu. Báo lỗi nếu không trang nào có. */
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

    private static void checkSize(Path excel) throws IOException {
        try (ZipFile zip = new ZipFile(excel.toFile())) {
            if (zip.stream().mapToLong(entry -> Math.max(0, entry.getSize())).sum() > LARGEST) {
                throw bad("File Excel này quá lớn. Hãy lưu nó thành file 'CSV UTF-8' rồi tải lên");
            }
        } catch (ZipException e) {
            throw bad("File Excel này bị hỏng, có thể do tải về chưa hết");
        }
    }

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

    /** Ô nằm ngoài các cột đã thấy thì ghi thêm vào cuối, để dòng đó bị báo lệch cột thay vì mất ô mà không ai biết. */
    private static String line(List<String> row, List<Integer> columns) {
        List<String> cells = new ArrayList<>(
                columns.stream().map(i -> i < row.size() ? row.get(i) : "").toList());
        IntStream.range(0, row.size())
                .filter(i -> !row.get(i).isEmpty() && Collections.binarySearch(columns, i) < 0)
                .forEach(i -> cells.add(row.get(i)));
        return String.join(",", cells.stream().map(ExcelFile::quoted).toList()) + "\n";
    }

    private static String quoted(String cell) {
        return cell.chars().anyMatch(c -> c == ',' || c == '"' || c == '\n' || c == '\r')
                ? '"' + cell.replace("\"", "\"\"") + '"'
                : cell;
    }

    private static int filled(List<String> row) {
        return (int) row.stream().filter(cell -> !cell.isEmpty()).count();
    }

    private static List<String> cells(Row row) {
        return IntStream.range(0, row.getCellCount())
                .mapToObj(i -> row.getOptionalCell(i).map(ExcelFile::text).orElse(""))
                .toList();
    }

    /** Giá trị thật của ô, không phải chữ đang hiện: số tiền hiện là 15.000.000 đ thì lấy 15000000. */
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

    private static boolean isDate(String format) {
        return format != null
                && DATE_PARTS.matcher(DECORATION.matcher(format).replaceAll("")).find();
    }

    private static String moment(LocalDateTime moment, BigDecimal days) {
        if (days.compareTo(BigDecimal.ONE) < 0) {
            return moment.toLocalTime().toString();
        }
        return moment.toLocalTime().equals(LocalTime.MIDNIGHT)
                ? moment.toLocalDate().toString()
                : MOMENT.format(moment);
    }
}

package vn.graphplatform.ingest.format;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Viết CSV để máy đọc lại được. Giá trị giữ nguyên từng chữ, nên khác với file kết quả thuật toán, ở đây không thêm dấu
 * nháy trước những ô giống công thức Excel.
 */
public final class CsvWriter {
    /** Excel nhìn chữ này để biết file là UTF-8. */
    public static final String BOM = "\uFEFF";

    private CsvWriter() {}

    public static String line(Collection<?> cells) {
        return cells.stream().map(CsvWriter::cell).collect(Collectors.joining(",", "", "\r\n"));
    }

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
}

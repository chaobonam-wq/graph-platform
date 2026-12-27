package vn.graphplatform.ingest.format;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Đọc CSV và những file chữ có dấu ngăn cột. Chỗ đang đọc là số dòng dữ liệu đã qua. */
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

    @Override
    public List<String> columns() {
        return columns;
    }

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

    @Override
    public String position() {
        return "" + count;
    }

    @Override
    public int percent() {
        return in.percent();
    }

    @Override
    public void close() {
        in.close();
    }

    private List<String> nextRecord() {
        if (first != null) {
            List<String> start = first;
            first = null;
            return start;
        }
        return record();
    }

    /** Các ô của dòng kế tiếp, bỏ qua dòng trống. Null là hết. */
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

    /** Cột không có tên thì đặt theo thứ tự. */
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
}

package vn.graphplatform.ingest.relational.domain;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.ingest.relational.domain.ColumnProfile.DateStyle;

/**
 * Những gì biết được về một file sau khi đọc thử phần đầu của nó (Data Profiling). Chỉ ghi điều thấy trong dữ liệu,
 * không suy diễn.
 */
public final class FileProfile {
    /**
     * Xem ngần này dòng đầu của mỗi file. Đủ để biết mỗi cột chứa gì, mà bộ nhớ vẫn có giới hạn dù file dài bao nhiêu.
     */
    static final int ROWS_READ = 20_000;

    /** @param open mỗi lần gọi là mở lại file từ đầu */
    public record Input(String table, Supplier<RowReader> open) {}

    private final Input input;
    private final Map<String, ColumnProfile> columns = new LinkedHashMap<>();
    private long rows;
    private boolean complete = true;

    FileProfile(Input input) {
        this.input = input;
        read(
                names -> names.forEach(name -> columns.put(name, new ColumnProfile(name))),
                sourceRow -> {
                    rows++;
                    sourceRow
                            .values()
                            .forEach((name, value) -> columns.computeIfAbsent(name, ColumnProfile::new)
                                    .see(text(value)));
                },
                () -> complete = false);
    }

    long rows() {
        return rows;
    }

    /** Đã đọc tới dòng cuối của file. */
    boolean complete() {
        return complete;
    }

    Collection<ColumnProfile> columns() {
        return columns.values();
    }

    ColumnProfile column(String name) {
        return columns.get(name);
    }

    boolean hasColumns(Collection<String> names) {
        return columns.keySet().containsAll(names);
    }

    /**
     * Cột phân biệt các dòng, chỉ dựa vào dữ liệu chứ không dựa vào tên cột. Người dùng luôn chọn lại được.
     *
     * <ol>
     * <li>cột đầu tiên, nếu nó không lặp và viết theo một dáng chung, như NG01, NG02. File dài thì bỏ qua vài dòng bị
     *     lặp</li>
     *   <li>cột mã bất kỳ, không lặp và có dáng chung</li>
     *   <li>cột đầu tiên, nếu nó không lặp</li>
     * </ol>
     *
     * @return rỗng nếu không cột nào như vậy. Thà để người dùng chọn còn hơn lấy nhầm cột lương chỉ vì chưa ai trùng
     *     lương
     */
    Optional<String> keyColumn() {
        List<ColumnProfile> candidates =
                columns.values().stream().filter(ColumnProfile::canBeKey).toList();
        Optional<ColumnProfile> first = columns.values().stream()
                .limit(1)
                .filter(ColumnProfile::canBeKey)
                .findFirst();
        return first.filter(column -> column.uniform() && (column.unique(rows) || column.nearlyUnique(rows)))
                .or(() -> candidates.stream()
                        .filter(column -> column.unique(rows) && column.coded() && column.uniform())
                        .findFirst())
                .or(() -> first.filter(column -> column.unique(rows)))
                .map(column -> column.name);
    }

    /**
     * Trong những bộ cột này, những bộ mà dòng nào cũng có đủ giá trị và không hai dòng nào giống nhau. Giữ nguyên thứ
     * tự.
     */
    List<List<String>> uniqueAmong(List<List<String>> wanted) {
        Map<List<String>, Set<String>> seen = new LinkedHashMap<>();
        wanted.forEach(names -> seen.put(names, new HashSet<>()));
        read(
                _ -> {},
                sourceRow -> seen.entrySet().removeIf(one -> !addsNew(sourceRow, one.getKey(), one.getValue())),
                () -> {});
        return List.copyOf(seen.keySet());
    }

    private static boolean addsNew(SourceRow sourceRow, List<String> names, Set<String> seen) {
        List<String> values =
                names.stream().map(name -> text(sourceRow.values().get(name))).toList();
        return !values.contains("") && seen.add(String.join("\n", values));
    }

    /**
     * File viết số kiểu Việt Nam, 1.234,5: có cột chỉ đọc được theo kiểu ấy, và không cột nào chỉ đọc được theo kiểu
     * kia.
     */
    boolean decimalComma() {
        return columns.values().stream().anyMatch(ColumnProfile::writesComma)
                && columns.values().stream().noneMatch(ColumnProfile::writesPoint);
    }

    /**
     * Kiểu viết ngày của file. Một việc nhập chỉ có một kiểu viết ngày, nên cột viết ngày theo kiểu khác đành để là
     * chữ.
     */
    Optional<DateStyle> dateStyle() {
        Optional<DateStyle> sure = columns.values().stream()
                .map(ColumnProfile::dateStyle)
                .filter(Objects::nonNull)
                .findFirst();
        return sure.or(() -> columns.values().stream()
                .map(ColumnProfile::nearDateStyle)
                .filter(Objects::nonNull)
                .findFirst());
    }

    /** Đọc phần đầu của file, bỏ qua dòng hỏng: lúc nhập thì những dòng ấy sẽ được báo. */
    private void read(Consumer<List<String>> onHeader, Consumer<SourceRow> onRow, Runnable onMore) {
        try (RowReader reader = input.open().get()) {
            if (reader.columns() != null) {
                onHeader.accept(reader.columns());
            }
            int count = 0;
            for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
                if (++count > ROWS_READ) {
                    onMore.run();
                    return;
                }
                if (sourceRow.problem() == null) {
                    onRow.accept(sourceRow);
                }
            }
        }
    }

    private static String text(Object value) {
        return value == null ? "" : SourceRow.text(value).strip();
    }
}

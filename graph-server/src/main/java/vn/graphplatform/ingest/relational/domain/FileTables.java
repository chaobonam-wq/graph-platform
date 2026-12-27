package vn.graphplatform.ingest.relational.domain;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Column;
import vn.graphplatform.ingest.connector.DatabaseTable.Evidence;
import vn.graphplatform.ingest.connector.DatabaseTable.ForeignKey;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.relational.domain.ColumnProfile.DateStyle;
import vn.graphplatform.ingest.relational.domain.FileProfile.Input;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/**
 * Xem một bộ file nói về cùng một chủ đề như các bảng của một cơ sở dữ liệu.
 *
 * <p>File không khai báo khóa ngoại. Cột nào có giá trị nằm gọn trong khóa của file khác thì được ghi lại thành một
 * <b>gợi ý</b> kèm số liệu (Inclusion Dependency), chứ không tự thành quan hệ: hai cột trùng giá trị chưa chắc đã nói
 * về cùng một thứ.
 */
public final class FileTables {
    /**
     * Một file nhìn như một bảng.
     *
     * @param dateFormat kiểu viết ngày trong file, null là kiểu mặc định
     * @param decimalComma file viết số kiểu 1.234,5
     */
    public record InspectedFile(DatabaseTable table, String dateFormat, boolean decimalComma) {}

    /** @param table file mà cột trỏ tới */
    private record Match(String table, Evidence evidence, int nameScore, int size) {}

    private final Map<String, FileProfile> files = new LinkedHashMap<>();
    /** Tên file → các cột phân biệt các dòng của nó, rỗng nếu không có. */
    private final Map<String, List<String>> keys = new HashMap<>();
    /**
     * Những file có khóa cũng là khóa của file khác, như hồ sơ sức khỏe của từng người. Cột ở file thứ ba thì trỏ tới
     * người.
     */
    private final Set<String> followers = new HashSet<>();
    /** Tên file → tên cột → chỗ mà cột ấy có vẻ trỏ tới. */
    private final Map<String, Map<String, Match>> matches = new HashMap<>();

    private FileTables(List<Input> inputs, Map<String, List<String>> chosenKeys) {
        for (Input input : inputs) {
            boolean added = files.put(input.table(), new FileProfile(input)) == null;
            check(added, "Có hai file cùng tên '%s', hãy đổi tên một file", input.table());
        }
        chosenKeys.forEach((table, columns) -> check(
                files.containsKey(table) && files.get(table).hasColumns(columns),
                "File '%s' không có cột đã chọn",
                table));
        files.forEach((table, file) -> keys.put(
                table,
                chosenKeys.getOrDefault(table, file.keyColumn().map(List::of).orElse(List.of()))));
        for (String table : files.keySet()) {
            if (keys.get(table).size() == 1 && match(table, keyOf(table)).isPresent()) {
                followers.add(table);
            }
        }
        files.keySet().forEach(table -> matches.put(table, matchesOf(table)));
        for (String table : files.keySet()) {
            if (!chosenKeys.containsKey(table)) {
                usePairAsKey(table);
            }
        }
    }

    /**
     * @param chosenKeys tên file → những cột người dùng đã chọn làm khóa, thay cho khóa máy tìm thấy
     */
    public static List<InspectedFile> inspect(List<Input> inputs, Map<String, List<String>> chosenKeys) {
        FileTables all = new FileTables(inputs, chosenKeys);
        return all.files.keySet().stream().map(all::table).toList();
    }

    private InspectedFile table(String table) {
        FileProfile file = files.get(table);
        boolean comma = file.decimalComma();
        DateStyle date = file.dateStyle().orElse(null);
        List<String> key = keys.get(table);
        List<Column> columns = file.columns().stream()
                .map(column -> {
                    // Khóa luôn là chữ, để mã như 00123 giữ được số 0 ở đầu.
                    boolean soleKey = key.equals(List.of(column.name));
                    return new Column(
                            column.name,
                            soleKey ? DataType.TEXT : column.type(comma, date),
                            column.optional(file.rows()),
                            column.canBeKey() && column.unique(file.rows()),
                            soleKey ? Set.of() : column.nearly(comma, date));
                })
                .toList();
        List<ForeignKey> suggestions = matches.get(table).entrySet().stream()
                .filter(match -> keys.get(match.getValue().table()).size() == 1)
                .map(match -> suggestion(match.getKey(), match.getValue()))
                .toList();
        return new InspectedFile(
                new DatabaseTable(new Name(null, table), columns, key, suggestions),
                date == null ? null : date.format,
                comma);
    }

    private ForeignKey suggestion(String column, Match match) {
        return new ForeignKey(
                List.of(column), new Name(null, match.table()), keys.get(match.table()), match.evidence());
    }

    private ColumnProfile keyOf(String table) {
        return files.get(table).column(keys.get(table).getFirst());
    }

    private Map<String, Match> matchesOf(String table) {
        Map<String, Match> found = new LinkedHashMap<>();
        for (ColumnProfile column : files.get(table).columns()) {
            match(table, column).ifPresent(match -> found.put(column.name, match));
        }
        return found;
    }

    /**
     * File mà cột này có vẻ trỏ tới. Nhiều file cùng khớp thì chọn file được cột gọi đúng tên, rồi tới file có nhiều
     * dòng nhất.
     */
    private Optional<Match> match(String table, ColumnProfile column) {
        boolean isKey = keys.get(table).equals(List.of(column.name));
        List<Match> found = new ArrayList<>();
        files.forEach((other, file) -> {
            if (keys.get(other).size() != 1 || isKey && other.equals(table)) {
                return;
            }
            ColumnProfile key = keyOf(other);
            int nameScore = nameScore(column.name, other, key.name);
            if (isKey && !extendsOther(table, column, key, nameScore)) {
                return;
            }
            if (!isKey && nameScore < 2 && followers.contains(other)) {
                return;
            }
            // Số thứ tự 1, 2, 3 trùng nhau thường chỉ là tình cờ, nên phải có thêm căn cứ ở tên cột.
            if (nameScore == 0 && !key.coded()) {
                return;
            }
            column.matches(key, file.complete())
                    .ifPresent(evidence -> found.add(new Match(other, evidence, nameScore, key.size())));
        });
        return found.stream().max(Comparator.comparingInt(Match::nameScore).thenComparingInt(Match::size));
    }

    /**
     * 2 nếu tên cột có tên của file kia, 1 nếu có tên cột khóa của nó, 0 nếu tên không nói gì. Chỉ so chữ với chữ,
     * không cần hiểu nghĩa.
     */
    private static int nameScore(String column, String table, String key) {
        if (GraphNaming.mentions(column, table)) {
            return 2;
        }
        return GraphNaming.isSpecific(key) && GraphNaming.mentions(column, key) ? 1 : 0;
    }

    /**
     * Hồ sơ sức khỏe có khóa là mã người thì trỏ tới người; còn người, cũng có khóa là mã người, thì không trỏ tới hồ
     * sơ sức khỏe.
     */
    private static boolean extendsOther(String table, ColumnProfile column, ColumnProfile otherKey, int nameScore) {
        return nameScore > 0 && !GraphNaming.mentions(column.name, table) && otherKey.size() >= column.size();
    }

    /**
     * File toàn quan hệ, như "ai quen ai", không có cột mã riêng nên lấy cặp hai đầu làm khóa. Cột đầu của nó cũng có
     * khi tình cờ không trùng, nhất là file ngắn.
     */
    private void usePairAsKey(String table) {
        List<String> pointing = List.copyOf(matches.get(table).keySet());
        if (pointing.size() >= 2 && pointing.containsAll(keys.get(table))) {
            keys.put(table, pairKey(files.get(table), pointing.subList(0, 2)));
        }
    }

    /** Cặp hai đầu, hoặc cặp ấy kèm thêm một cột nếu một cặp có nhiều dòng. Không có thì rỗng. */
    private static List<String> pairKey(FileProfile file, List<String> pair) {
        if (!file.uniqueAmong(List.of(pair)).isEmpty()) {
            return pair;
        }
        List<List<String>> triples = file.columns().stream()
                .map(column -> column.name)
                .filter(name -> !pair.contains(name))
                .map(name -> List.of(pair.getFirst(), pair.getLast(), name))
                .toList();
        return file.uniqueAmong(triples).stream().findFirst().orElse(List.of());
    }
}

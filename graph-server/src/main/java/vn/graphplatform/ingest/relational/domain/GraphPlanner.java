package vn.graphplatform.ingest.relational.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Column;
import vn.graphplatform.ingest.connector.DatabaseTable.ForeignKey;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.load.Mapping.EdgeRule;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Field;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Link;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Note;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Remark;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.TablePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/**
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
    private final Map<Name, DatabaseTable> tables = new LinkedHashMap<>();
    private final Schema schema;
    private final PastImports past;
    private final boolean acceptSuggestions;

    /** Mọi mối nối dùng được của từng bảng, kể cả mối nối mới chỉ là gợi ý. */
    private final Map<Name, List<ForeignKey>> links = new HashMap<>();
    /** Những mối nối sẽ thành quan hệ. */
    private final Map<Name, List<ForeignKey>> confirmed = new HashMap<>();

    private final Map<Name, Use> uses = new HashMap<>();
    private final Map<Name, String> vertexLabels = new HashMap<>();
    /** Tên loại cạnh đã có chủ → nó nối gì với gì, xem {@link #shape}. */
    private final Map<String, String> edgeLabels = new HashMap<>();

    private GraphPlanner(
            List<DatabaseTable> tables, Schema schema, Map<Name, Mapping> before, boolean acceptSuggestions) {
        this.schema = schema;
        this.acceptSuggestions = acceptSuggestions;
        tables.forEach(table -> this.tables.put(table.name(), table));
        this.past = new PastImports(this.tables, before, schema);
        for (EdgeLabel label : schema.edgeLabels()) {
            edgeLabels.put(
                    label.name(),
                    shape(
                            label.sourceLabel(),
                            label.targetLabel(),
                            label.sortKeys().size()));
        }
    }

    /**
     * @param before bảng → ánh xạ của lần nhập gần nhất
     * @param acceptSuggestions người dùng đồng ý dùng hết các mối nối mà máy thấy trong dữ liệu
     */
    public static DatabasePlan propose(
            List<DatabaseTable> tables, Schema schema, Map<Name, Mapping> before, boolean acceptSuggestions) {
        return new GraphPlanner(tables, schema, before, acceptSuggestions).propose();
    }

    private DatabasePlan propose() {
        Set<Name> referenced = new HashSet<>();
        for (DatabaseTable table : tables.values()) {
            List<ForeignKey> usable = usableLinks(table);
            links.put(table.name(), usable);
            confirmed.put(
                    table.name(),
                    usable.stream().filter(link -> isConfirmed(table, link)).toList());
            usable.forEach(link -> referenced.add(link.target()));
        }
        for (DatabaseTable table : tables.values()) {
            uses.put(table.name(), useOf(table, referenced.contains(table.name())));
        }
        Set<String> taken = new HashSet<>();
        for (DatabaseTable table : tables.values()) {
            Use use = uses.get(table.name());
            if (use != Use.EDGE && use != Use.EXTEND) {
                vertexLabels.put(table.name(), vertexLabel(table, taken));
            }
        }
        return new DatabasePlan(tables.values().stream().map(this::plan).toList());
    }

    // ---- Mối nối ----

    private List<ForeignKey> usableLinks(DatabaseTable table) {
        List<ForeignKey> known = table.foreignKeys().stream()
                .filter(this::pointsToKey)
                .map(this::inKeyOrder)
                .toList();
        return Stream.concat(known.stream(), past.addedByUser(table, known).stream())
                .toList();
    }

    /** Khóa ngoại dùng được: bảng kia cũng được chọn, và nó trỏ đúng vào khóa chính của bảng kia. */
    private boolean pointsToKey(ForeignKey link) {
        DatabaseTable target = tables.get(link.target());
        return target != null && keyed(target) && sameColumns(link.targetColumns(), target.primaryKey());
    }

    private ForeignKey inKeyOrder(ForeignKey link) {
        List<String> order = tables.get(link.target()).primaryKey();
        List<String> columns = order.stream()
                .map(column -> link.columns().get(link.targetColumns().indexOf(column)))
                .toList();
        return new ForeignKey(columns, link.target(), order, link.evidence());
    }

    private boolean isConfirmed(DatabaseTable table, ForeignKey link) {
        if (acceptSuggestions && !link.declared()) {
            return true;
        }
        return past.used(table, link).orElse(link.declared());
    }

    // ---- Mỗi bảng thành gì ----

    private Use useOf(DatabaseTable table, boolean referenced) {
        Optional<Use> before = past.use(table);
        if (before.isPresent()
                && before.get() == Use.EDGE
                && confirmed.get(table.name()).size() == 2) {
            return Use.EDGE;
        }
        if (before.isEmpty() && !referenced && isJoin(table)) {
            return Use.EDGE;
        }
        if (!referenced && identity(table).isPresent()) {
            return Use.EXTEND;
        }
        return keyed(table) ? Use.VERTEX : Use.SKIP;
    }

    /** Có khóa chính, và khóa ấy làm được khóa của đỉnh. */
    static boolean keyed(DatabaseTable table) {
        return !table.primaryKey().isEmpty()
                && table.columns().stream()
                        .filter(column -> table.primaryKey().contains(column.name()))
                        .allMatch(GraphPlanner::importable);
    }

    /**
     * Bảng chỉ để nối. Không có khóa chính thì không thành đỉnh được, nhưng nối đúng hai bảng thì vẫn thành cạnh được.
     */
    private boolean isJoin(DatabaseTable table) {
        List<ForeignKey> ends = confirmed.get(table.name());
        return ends.size() == 2
                && (table.primaryKey().isEmpty()
                        || ends.stream().allMatch(link -> table.primaryKey().containsAll(link.columns())));
    }

    /** Khóa ngoại cũng chính là khóa chính, nên mỗi dòng ứng với đúng một dòng của bảng kia. */
    private Optional<ForeignKey> identity(DatabaseTable table) {
        return confirmed.get(table.name()).stream()
                .filter(link -> !link.target().equals(table.name()) && sameColumns(link.columns(), table.primaryKey()))
                .findFirst();
    }

    /**
     * Dòng có mã riêng nên là một đối tượng, nhưng cũng nối đủ hai dòng của cùng một bảng: người dùng có thể muốn vẽ
     * thành đường nối.
     */
    private boolean couldBeEdge(DatabaseTable table) {
        List<ForeignKey> ends = confirmed.get(table.name());
        return uses.get(table.name()) == Use.VERTEX
                && ends.size() == 2
                && ends.getFirst().target().equals(ends.getLast().target())
                && !ends.getFirst().target().equals(table.name())
                && ends.stream()
                        .flatMap(link -> link.columns().stream())
                        .noneMatch(column -> table.primaryKey().contains(column) || isOptional(table, column));
    }

    private static boolean isOptional(DatabaseTable table, String name) {
        return table.columns().stream().anyMatch(column -> column.name().equals(name) && column.optional());
    }

    private static boolean importable(Column column) {
        return column.type() != null && column.type() != DataType.BLOB;
    }

    // ---- Phương án của một bảng ----

    private TablePlan plan(DatabaseTable table) {
        Use use = uses.get(table.name());
        List<ForeignKey> ordered = use == Use.EDGE ? endsFirst(table) : links.get(table.name());
        String label = switch (use) {
            case EDGE -> pairLabel(table, ordered.get(0), ordered.get(1));
            case EXTEND -> vertexLabels.get(identity(table).orElseThrow().target());
            case VERTEX, SKIP -> vertexLabels.get(table.name());
        };
        List<Link> planned =
                ordered.stream().map(link -> link(table, label, link)).toList();
        String display = use == Use.EXTEND ? null : displayColumn(table);
        return new TablePlan(
                table.name().schema(), table.name().table(), use, label, display, fields(table), planned, notes(table));
    }

    /** Cột khóa đứng trước, đúng thứ tự của khóa: người dùng tự nối bảng khác vào thì ghép từng cột theo thứ tự này. */
    private static List<Field> fields(DatabaseTable table) {
        List<String> key = table.primaryKey();
        return table.columns().stream()
                .filter(column -> column.type() != null)
                .sorted(Comparator.comparingInt(
                        column -> key.contains(column.name()) ? key.indexOf(column.name()) : key.size()))
                .map(column -> new Field(
                        column.name(),
                        column.type(),
                        key.contains(column.name()),
                        column.distinct(),
                        importable(column)))
                .toList();
    }

    private static String displayColumn(DatabaseTable table) {
        return table.columns().stream()
                .filter(column ->
                        column.type() == DataType.TEXT && !table.primaryKey().contains(column.name()))
                .map(Column::name)
                .filter(GraphNaming::isDisplayName)
                .findFirst()
                .orElse(null);
    }

    private List<Note> notes(DatabaseTable table) {
        Use use = uses.get(table.name());
        List<Note> notes = new ArrayList<>();
        if (use == Use.SKIP) {
            notes.add(new Note(Remark.NO_KEY, table.primaryKey(), null));
        }
        if (use == Use.EDGE && table.primaryKey().isEmpty()) {
            notes.add(new Note(Remark.ROWS_MERGED, List.of(), null));
        }
        if (couldBeEdge(table)) {
            notes.add(new Note(
                    Remark.COULD_BE_EDGE,
                    List.of(),
                    confirmed.get(table.name()).getFirst().target().toString()));
        }
        for (ForeignKey key : table.foreignKeys()) {
            if (pointsToKey(key)) {
                continue;
            }
            Remark remark = tables.containsKey(key.target()) ? Remark.NOT_ON_KEY : Remark.OUTSIDE;
            notes.add(new Note(remark, key.columns(), key.target().toString()));
        }
        List<String> left = table.columns().stream()
                .filter(column -> !importable(column))
                .map(Column::name)
                .toList();
        if (!left.isEmpty()) {
            notes.add(new Note(Remark.NOT_IMPORTED, left, null));
        }
        return notes;
    }

    /**
     * Mối nối sang bảng khác. Tên là tên cột, chiều là chiều cột trỏ tới; người dùng đã đổi ở lần trước thì theo lần
     * trước.
     */
    private Link link(DatabaseTable table, String label, ForeignKey link) {
        boolean use = confirmed.get(table.name()).contains(link);
        String target = vertexLabels.get(link.target());
        String wanted = edgeName(link);
        if (uses.get(table.name()) == Use.EDGE) {
            return toLink(link, wanted, false, use);
        }

        Optional<EdgeRule> before = past.rule(table, link);
        if (before.isPresent()) {
            boolean inward = before.get().source().equals(link.columns());
            String shape = inward ? shape(target, label, 0) : shape(label, target, 0);
            if (shape.equals(edgeLabels.get(before.get().label()))) {
                edgeLabels.put(before.get().label(), "");
                return toLink(link, before.get().label(), inward, use);
            }
        }
        return toLink(link, freeEdgeLabel(wanted, table.name(), shape(label, target, 0)), false, use);
    }

    private static Link toLink(ForeignKey link, String label, boolean inward, boolean use) {
        return new Link(
                link.columns(), link.target().schema(), link.target().table(), label, inward, use, link.evidence());
    }

    /**
     * Bảng nối thì cạnh đi từ mối nối thứ nhất tới mối nối thứ hai. Lần trước người dùng đã đổi chiều thì giữ chiều ấy.
     */
    private List<ForeignKey> endsFirst(DatabaseTable table) {
        List<ForeignKey> ends = confirmed.get(table.name());
        boolean turned = past.pairRule(table)
                .filter(rule -> rule.source().equals(ends.getLast().columns()))
                .isPresent();
        return Stream.concat(
                        (turned ? ends.reversed() : ends).stream(),
                        links.get(table.name()).stream().filter(link -> !ends.contains(link)))
                .toList();
    }

    // ---- Tên ----

    private String vertexLabel(DatabaseTable table, Set<String> taken) {
        Predicate<String> free = name -> !taken.contains(name)
                && schema.vertexLabels().stream()
                        .filter(old -> old.name().equals(name))
                        .allMatch(old -> sameKey(old, table));
        String wanted = GraphNaming.clean(table.name().table());
        String longer =
                GraphNaming.clean(wanted + "_" + GraphNaming.clean(table.name().schema()));
        String label = past.vertexLabel(table).filter(free).orElseGet(() -> firstFree(wanted, longer, free));
        taken.add(label);
        return label;
    }

    private String pairLabel(DatabaseTable table, ForeignKey from, ForeignKey to) {
        long sortKeys = table.primaryKey().stream()
                .filter(column ->
                        !from.columns().contains(column) && !to.columns().contains(column))
                .count();
        String shape = shape(vertexLabels.get(from.target()), vertexLabels.get(to.target()), (int) sortKeys);
        Optional<String> before =
                past.pairRule(table).map(EdgeRule::label).filter(label -> shape.equals(edgeLabels.get(label)));
        if (before.isPresent()) {
            edgeLabels.put(before.get(), "");
            return before.get();
        }
        return freeEdgeLabel(GraphNaming.clean(table.name().table()), table.name(), shape);
    }

    /** Tên cột, để nguyên như trong nguồn. Tên cột toàn dấu lạ thì lấy tên bảng kia. */
    private static String edgeName(ForeignKey link) {
        String name = GraphNaming.clean(String.join("_", link.columns()));
        return name.isEmpty() ? GraphNaming.clean(link.target().table()) : name;
    }

    /**
     * Tên loại cạnh chưa dùng cho hai loại đỉnh khác. Loại cạnh cùng tên của lần nhập trước, nối đúng hai loại này, thì
     * dùng tiếp.
     */
    private String freeEdgeLabel(String wanted, Name from, String shape) {
        String owner = GraphNaming.clean(from.table());
        String longer = wanted.equals(owner) ? wanted : wanted + "_" + owner;
        String label = firstFree(
                wanted, longer, name -> edgeLabels.getOrDefault(name, shape).equals(shape));
        edgeLabels.put(label, "");
        return label;
    }

    private static String firstFree(String wanted, String longer, Predicate<String> free) {
        if (free.test(wanted)) {
            return wanted;
        }
        if (free.test(longer)) {
            return longer;
        }
        int turn = 2;
        while (!free.test(longer + "_" + turn)) {
            turn++;
        }
        return longer + "_" + turn;
    }

    /** Hai loại cạnh nhập chung được khi cùng nối hai loại đỉnh này và phân biệt các cạnh bằng ngần ấy khóa. */
    private static String shape(String source, String target, int keys) {
        return source + "\n" + target + "\n" + keys;
    }

    /**
     * Loại đỉnh đã có phân biệt các đỉnh bằng đúng những cột này, nên nhập thêm vào nó được. Tên thuộc tính có thể đã
     * phải thêm tên loại vào sau, xem {@link #propertyName}.
     */
    static boolean sameKey(VertexLabel label, DatabaseTable table) {
        List<String> keys = label.primaryKeys();
        List<String> columns = table.primaryKey();
        return label.idStrategy() == IdStrategy.PRIMARY_KEY
                && keys.size() == columns.size()
                && IntStream.range(0, keys.size()).allMatch(at -> isPropertyOf(keys.get(at), columns.get(at), label));
    }

    /** Thuộc tính này được đặt tên từ cột ấy, theo một trong các tên mà {@link #propertyName} có thể sinh ra. */
    private static boolean isPropertyOf(String property, String column, VertexLabel label) {
        return IntStream.range(0, 3).anyMatch(turn -> property.equals(propertyName(column, label.name(), turn)));
    }

    /**
     * Tên thuộc tính cho một cột. Thuộc tính dùng chung cho cả đồ thị, nên tên đã dùng cho kiểu khác thì phải thử tên
     * khác.
     *
     * @param turn lần thử thứ mấy, bắt đầu từ 0
     */
    static String propertyName(String column, String owner, int turn) {
        String wanted = GraphNaming.clean(column).isEmpty() ? "cột" : GraphNaming.clean(column);
        return switch (turn) {
            case 0 -> wanted;
            case 1 -> wanted + "_" + owner;
            default -> wanted + "_" + owner + "_" + turn;
        };
    }

    private static boolean sameColumns(List<String> one, List<String> other) {
        return new HashSet<>(one).equals(new HashSet<>(other));
    }
}

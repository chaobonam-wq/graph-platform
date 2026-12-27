package vn.graphplatform.ingest.relational.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Column;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.load.Mapping.EdgeRule;
import vn.graphplatform.ingest.load.Mapping.Existing;
import vn.graphplatform.ingest.load.Mapping.VertexRule;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Field;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Link;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.TablePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Đổi phương án đã duyệt thành câu lệnh khai báo cấu trúc và một ánh xạ nhập cho từng bảng.
 *
 * <p>Mỗi khóa ngoại được ghi thành hai thứ: đỉnh ở đầu kia, chỉ có khóa, rồi mới tới cạnh. Nhờ vậy các bảng nhập theo
 * thứ tự nào cũng được, kể cả hai bảng trỏ vòng tới nhau; bảng kia nhập tới thì điền nốt phần còn thiếu của đỉnh.
 */
public final class PlanWriter {
    /**
     * @param script câu lệnh khai báo cấu trúc, chạy lại lần nữa cũng không sao
     * @param mappings ánh xạ của từng bảng, bảng thành đỉnh đứng trước
     */
    public record Result(String script, Map<Name, Mapping> mappings) {}

    /**
     * @param keys tên thuộc tính ứng với từng cột khóa chính
     * @param taken mọi tên thuộc tính loại này đã dùng
     */
    private record PlannedVertex(String label, List<String> keys, Set<String> taken) {}

    private final DatabasePlan plan;
    private final Map<Name, DatabaseTable> tables;
    private final Schema schema;
    /** Mọi thuộc tính, kể cả thuộc tính sắp khai báo: tên → kiểu. Null là tên đã có chủ nhưng không dùng lại được. */
    private final Map<String, DataType> properties = new HashMap<>();

    private final Map<Name, PlannedVertex> kinds = new LinkedHashMap<>();
    /** Những loại cạnh của phương án này: tên → hai đầu. */
    private final Map<String, String> edges = new HashMap<>();

    private final StringBuilder script = new StringBuilder();

    private PlanWriter(DatabasePlan plan, List<DatabaseTable> tables, Schema schema) {
        this.plan = plan;
        this.tables = tables.stream().collect(Collectors.toMap(DatabaseTable::name, Function.identity()));
        this.schema = schema;
        schema.properties()
                .forEach(key -> properties.put(
                        key.name(),
                        key.cardinality() == Cardinality.SINGLE && key.writeType() == WriteType.OLTP
                                ? key.dataType()
                                : null));
    }

    public static Result write(DatabasePlan plan, List<DatabaseTable> tables, Schema schema) {
        return new PlanWriter(plan, tables, schema).write();
    }

    private Result write() {
        // Loại được nhiều bảng trỏ tới nhất là nhân vật chính, đứng đầu thì màn hình nào mở ra cũng thấy nó trước.
        List<TablePlan> vertices = plan.tables().stream()
                .filter(table -> table.use() == Use.VERTEX)
                .sorted(Comparator.comparingLong(this::pointedTo).reversed())
                .toList();
        List<TablePlan> joins =
                plan.tables().stream().filter(table -> table.use() == Use.EDGE).toList();
        check(!vertices.isEmpty(), "Chưa có bảng nào được chọn làm đối tượng");
        Map<Name, Map<String, String>> fields = new HashMap<>();
        for (TablePlan table : vertices) {
            fields.put(table.name(), declareVertex(table));
        }
        Map<Name, Mapping> mappings = new LinkedHashMap<>();
        for (TablePlan table : vertices) {
            mappings.put(
                    table.name(),
                    mapVertex(
                            table,
                            kinds.get(table.name()),
                            real(table).primaryKey(),
                            fields.get(table.name()),
                            links(table)));
        }
        for (TablePlan table : plan.tables().stream()
                .filter(table -> table.use() == Use.EXTEND)
                .toList()) {
            mappings.put(table.name(), mapExtension(table));
        }
        for (TablePlan table : joins) {
            mappings.put(table.name(), mapEdge(table));
        }
        return new Result(script.toString(), mappings);
    }

    private long pointedTo(TablePlan target) {
        return plan.tables().stream()
                .filter(table -> table.use() != Use.SKIP)
                .flatMap(TablePlan::used)
                .filter(link -> link.target().equals(target.name()))
                .count();
    }

    /** Khai báo một loại đỉnh. Trả về tên thuộc tính → tên cột, gồm cả khóa. */
    private Map<String, String> declareVertex(TablePlan table) {
        DatabaseTable real = real(table);
        String label = label(table.label(), "Bảng '%s' chưa có tên loại đỉnh", table.name());
        check(
                kinds.values().stream().noneMatch(kind -> kind.label().equals(label)),
                "Hai bảng cùng thành loại đỉnh '%s', hãy đặt tên khác",
                label);
        check(
                GraphPlanner.keyed(real),
                "Bảng '%s' không có khóa chính nên không phân biệt được các dòng",
                table.name());
        Optional<VertexLabel> old = schema.vertexLabels().stream()
                .filter(one -> one.name().equals(label))
                .findFirst();
        check(
                old.isEmpty() || GraphPlanner.sameKey(old.get(), real),
                "Đồ thị đã có loại đỉnh '%s' dùng khóa khác, hãy đặt tên khác",
                label);

        Set<String> taken = new HashSet<>();
        List<String> keys = old.map(VertexLabel::primaryKeys)
                .orElseGet(() -> real.primaryKey().stream()
                        .map(column -> property(column, keyType(type(real, column)), label, taken))
                        .toList());
        taken.addAll(keys);
        kinds.put(table.name(), new PlannedVertex(label, keys, taken));
        Map<String, String> fields = fields(table, real, label, taken, links(table), real.primaryKey());
        List<String> display = fields.entrySet().stream()
                .filter(field -> field.getValue().equals(table.display()))
                .map(Map.Entry::getKey)
                .toList();
        for (int i = 0; i < keys.size(); i++) {
            fields.put(keys.get(i), real.primaryKey().get(i));
        }

        List<String> others =
                fields.keySet().stream().filter(name -> !keys.contains(name)).toList();
        if (old.isPresent()) {
            append("vertexLabel", old.get(), others);
        } else {
            script.append("schema.vertexLabel(")
                    .append(quote(label))
                    .append(").usePrimaryKeyId()")
                    .append(call("primaryKeys", keys))
                    .append(call("properties", List.copyOf(fields.keySet())))
                    .append(call("nullableKeys", others))
                    .append(call("displayFields", display.isEmpty() ? keys : display))
                    .append(".create()\n");
        }
        return fields;
    }

    /** Thêm thông tin vào đỉnh của bảng kia. Các mối nối còn lại cũng đi từ đỉnh ấy. */
    private Mapping mapExtension(TablePlan table) {
        DatabaseTable real = real(table);
        List<Link> links = links(table);
        Link identity = links.stream()
                .filter(link -> new HashSet<>(link.columns()).equals(new HashSet<>(real.primaryKey())))
                .findFirst()
                .orElseThrow(() -> bad(
                        "Bảng '%s' chỉ ghi thêm thông tin cho bảng khác, mà bảng ấy không được nhập làm đối tượng",
                        table.name()));
        PlannedVertex kind = kinds.get(identity.target());
        Map<String, String> fields = fields(table, real, kind.label(), kind.taken(), links, real.primaryKey());
        List<String> added = List.copyOf(fields.keySet());
        Optional<VertexLabel> old = schema.vertexLabels().stream()
                .filter(one -> one.name().equals(kind.label()))
                .findFirst();
        if (old.isPresent()) {
            append("vertexLabel", old.get(), added);
        } else if (!added.isEmpty()) {
            append("vertexLabel", kind.label(), added);
        }
        for (int i = 0; i < kind.keys().size(); i++) {
            fields.put(kind.keys().get(i), identity.columns().get(i));
        }
        return mapVertex(
                table,
                kind,
                identity.columns(),
                fields,
                links.stream().filter(link -> link != identity).toList());
    }

    /** @param key các cột ghi khóa của đỉnh, theo thứ tự khóa của loại đỉnh */
    private Mapping mapVertex(
            TablePlan table, PlannedVertex kind, List<String> key, Map<String, String> fields, List<Link> links) {
        List<VertexRule> vertices = new ArrayList<>(List.of(rule(kind.label(), fields)));
        List<EdgeRule> relations = new ArrayList<>();
        for (Link link : links) {
            PlannedVertex target = kinds.get(link.target());
            String label = label(link.label(), "Mối nối từ bảng '%s' chưa có tên quan hệ", table.name());
            declareEdge(label, link.inward() ? target : kind, link.inward() ? kind : target, List.of(), List.of());
            vertices.add(end(target, link));
            relations.add(new EdgeRule(
                    label,
                    link.inward() ? link.columns() : key,
                    link.inward() ? key : link.columns(),
                    Map.of(),
                    Existing.MERGE,
                    null));
        }
        return mapping(vertices, relations);
    }

    private Mapping mapEdge(TablePlan table) {
        DatabaseTable real = real(table);
        String label = label(table.label(), "Bảng '%s' chưa có tên quan hệ", table.name());
        List<Link> ends = links(table);
        check(
                ends.size() == 2,
                "Bảng '%s' thành quan hệ thì phải nối đúng hai bảng, và cả hai đều được nhập",
                table.name());
        Link from = ends.getFirst();
        Link to = ends.getLast();
        Set<String> taken = new HashSet<>();
        // Khóa chính còn cột nào ngoài hai đầu thì một cặp có thể nối với nhau nhiều lần, phân biệt bằng cột đó.
        List<String> extra = real.primaryKey().stream()
                .filter(column ->
                        !from.columns().contains(column) && !to.columns().contains(column))
                .toList();
        List<String> keys = extra.stream()
                .map(column -> property(column, keyType(type(real, column)), label, taken))
                .toList();
        Map<String, String> fields = fields(table, real, label, taken, ends, extra);
        List<String> others = List.copyOf(fields.keySet());
        for (int i = 0; i < keys.size(); i++) {
            fields.put(keys.get(i), extra.get(i));
        }
        PlannedVertex source = kinds.get(from.target());
        PlannedVertex target = kinds.get(to.target());
        declareEdge(label, source, target, keys, others);
        return mapping(
                List.of(end(source, from), end(target, to)),
                List.of(new EdgeRule(label, from.columns(), to.columns(), fields, Existing.MERGE, null)));
    }

    private void declareEdge(
            String label, PlannedVertex source, PlannedVertex target, List<String> keys, List<String> others) {
        String ends = source.label() + "\n" + target.label();
        check(edges.putIfAbsent(label, ends) == null, "Hai mối nối cùng tên '%s', hãy đặt tên khác nhau", label);
        Optional<EdgeLabel> old = schema.edgeLabels().stream()
                .filter(one -> one.name().equals(label))
                .findFirst();
        if (old.isPresent()) {
            EdgeLabel known = old.get();
            check(
                    known.edgelabelType() == EdgeLabel.Type.NORMAL
                            && ends.equals(known.sourceLabel() + "\n" + known.targetLabel())
                            && known.sortKeys().equals(keys),
                    "Đồ thị đã có loại cạnh '%s' nối kiểu khác, hãy đặt tên khác",
                    label);
            append("edgeLabel", known, others);
            return;
        }
        List<String> all = new ArrayList<>(keys);
        all.addAll(others);
        script.append("schema.edgeLabel(")
                .append(quote(label))
                .append(')')
                .append(call("link", List.of(source.label(), target.label())))
                .append(keys.isEmpty() ? "" : ".multiTimes()")
                .append(call("sortKeys", keys))
                .append(call("properties", all))
                .append(call("nullableKeys", others))
                .append(".create()\n");
    }

    /** Thêm vào loại đã có những thuộc tính nó chưa có. */
    private void append(String what, Label label, List<String> names) {
        List<String> missing =
                names.stream().filter(name -> label.property(name).isEmpty()).toList();
        if (!missing.isEmpty()) {
            append(what, label.name(), missing);
        }
    }

    private void append(String what, String label, List<String> missing) {
        script.append("schema.")
                .append(what)
                .append('(')
                .append(quote(label))
                .append(')')
                .append(call("properties", missing))
                .append(call("nullableKeys", missing))
                .append(".append()\n");
    }

    /** Đỉnh ở đầu kia của khóa ngoại, chỉ có khóa. */
    private static VertexRule end(PlannedVertex kind, Link link) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (int i = 0; i < kind.keys().size(); i++) {
            fields.put(kind.keys().get(i), link.columns().get(i));
        }
        return rule(kind.label(), fields);
    }

    private static VertexRule rule(String label, Map<String, String> fields) {
        return new VertexRule(label, null, fields, Existing.MERGE, null);
    }

    private static Mapping mapping(List<VertexRule> vertices, List<EdgeRule> edges) {
        return new Mapping(vertices, edges, null, null, false, null, null, null);
    }

    /**
     * Những cột thành thuộc tính: tên thuộc tính → tên cột. Bỏ cột đã thành quan hệ và những cột trong {@code apart}.
     */
    private Map<String, String> fields(
            TablePlan table,
            DatabaseTable real,
            String label,
            Set<String> taken,
            List<Link> links,
            List<String> apart) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (Field field : table.fields()) {
            String column = field.column();
            if (!field.use()
                    || apart.contains(column)
                    || links.stream().anyMatch(link -> link.columns().contains(column))) {
                continue;
            }
            DataType type = kept(column(real, column), label);
            if (type != null) {
                fields.put(property(column, type, label, taken), column);
            }
        }
        return fields;
    }

    /** Những mối nối được giữ và có bảng ở đầu kia được nhập, sau khi đã đối chiếu với khóa ngoại thật. */
    private List<Link> links(TablePlan table) {
        DatabaseTable real = real(table);
        return table.used()
                .filter(link -> plan.of(link.target())
                        .filter(target -> target.use() == Use.VERTEX)
                        .isPresent())
                .peek(link -> {
                    DatabaseTable target = real(plan.of(link.target()).orElseThrow());
                    check(
                            link.columns().size() == target.primaryKey().size()
                                    && link.columns().stream().allMatch(column -> type(real, column) != null),
                            "Mối nối từ bảng '%s' tới bảng '%s' không khớp với khóa của chúng",
                            real.name(),
                            target.name());
                })
                .toList();
    }

    /**
     * Thuộc tính cho một cột. Thuộc tính dùng chung cho cả đồ thị, nên tên đã dùng cho kiểu khác thì thêm tên loại vào
     * sau.
     *
     * @param taken những tên đã dùng trong cùng loại này
     */
    private String property(String column, DataType type, String owner, Set<String> taken) {
        for (int turn = 0; ; turn++) {
            String name = GraphPlanner.propertyName(column, owner, turn);
            if (taken.contains(name)) {
                continue;
            }
            if (!properties.containsKey(name)) {
                properties.put(name, type);
                script.append("schema.propertyKey(")
                        .append(quote(name))
                        .append(").")
                        .append(
                                type == DataType.UUID
                                        ? "asUUID"
                                        : "as" + type.name().charAt(0)
                                                + type.name().substring(1).toLowerCase(Locale.ROOT))
                        .append("().create()\n");
            } else if (properties.get(name) != type && properties.get(name) != DataType.TEXT) {
                continue;
            }
            taken.add(name);
            return name;
        }
    }

    /** Số lẻ làm khóa thì hai cách viết của cùng một số có thể ra hai đỉnh, nên giữ nguyên dạng chữ. */
    private static DataType keyType(DataType type) {
        return type == DataType.DOUBLE ? DataType.TEXT : type;
    }

    private DatabaseTable real(TablePlan table) {
        DatabaseTable real = tables.get(table.name());
        if (real == null) {
            throw bad("Cơ sở dữ liệu không còn bảng '%s', hãy đề xuất lại", table.name());
        }
        return real;
    }

    /**
     * Loại đã có thuộc tính này thì giữ kiểu cũ nếu cột vẫn viết được theo kiểu ấy; vài ô viết sai sẽ được báo là dòng
     * hỏng.
     */
    private DataType kept(Column column, String label) {
        if (column == null) {
            return null;
        }
        String name = GraphPlanner.propertyName(column.name(), label, 0);
        boolean known = Stream.concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
                .anyMatch(one -> one.name().equals(label) && one.property(name).isPresent());
        DataType old = known ? properties.get(name) : null;
        return old != null && column.nearly().contains(widest(old)) ? old : column.type();
    }

    /** Khi đoán kiểu của cột, số nguyên luôn được tính là LONG và số thực luôn là DOUBLE. */
    private static DataType widest(DataType type) {
        return switch (type) {
            case INT -> DataType.LONG;
            case FLOAT -> DataType.DOUBLE;
            default -> type;
        };
    }

    private static DataType type(DatabaseTable table, String name) {
        Column column = column(table, name);
        return column == null ? null : column.type();
    }

    private static Column column(DatabaseTable table, String name) {
        return table.columns().stream()
                .filter(one -> one.name().equals(name))
                .findFirst()
                .orElse(null);
    }

    private static String label(String text, String missing, Name table) {
        String label = GraphNaming.clean(text);
        check(!label.isEmpty(), missing, table);
        return label;
    }

    private static String call(String name, List<String> args) {
        return args.isEmpty()
                ? ""
                : args.stream().map(PlanWriter::quote).collect(Collectors.joining(", ", "." + name + "(", ")"));
    }

    private static String quote(String text) {
        return "'" + text.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }
}

package vn.graphplatform.ai.ask.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.shared.text.WordTokenizer;

/**
 * Vài câu Cypher mẫu viết bằng chính các loại của đồ thị đang hỏi. Mô hình nhỏ bắt chước ví dụ giỏi hơn làm theo lời
 * dặn, và ví dụ viết bằng tên lạ thì nó chép luôn cả tên lạ đó vào câu trả lời.
 */
public final class SchemaExamples {
    private static final int EDGES = 3;
    private static final Set<DataType> NUMBERS =
            Set.of(DataType.BYTE, DataType.INT, DataType.LONG, DataType.FLOAT, DataType.DOUBLE);

    private final Schema schema;
    private final Map<String, Map<String, List<String>>> samples;
    private final List<String> lines = new ArrayList<>();

    private SchemaExamples(Schema schema, Map<String, Map<String, List<String>>> samples) {
        this.schema = schema;
        this.samples = samples;
    }

    /** @param question để chọn ví dụ gần với điều đang hỏi. Trả về chuỗi rỗng nếu schema chưa đủ để viết ví dụ nào. */
    public static String write(Schema schema, Map<String, Map<String, List<String>>> samples, String question) {
        SchemaExamples examples = new SchemaExamples(schema, samples);
        schema.vertexLabels().stream().limit(1).forEach(examples::vertex);
        List<EdgeLabel> edges = closest(schema, WordTokenizer.of(question));
        edges.stream().limit(1).forEach(examples::missing);
        examples.dated(edges);
        examples.combined(edges);
        // Mô hình nhỏ bắt chước nhất câu đứng gần câu hỏi, nên loại cạnh hợp nhất đứng cuối.
        edges.reversed().forEach(examples::edge);
        edges.stream().limit(1).forEach(examples::through);
        return examples.lines.isEmpty() ? "" : "# Câu mẫu với chính đồ thị này\n\n" + String.join("\n", examples.lines);
    }

    /**
     * Những loại cạnh có tên giống câu hỏi nhất. Đồ thị nhiều loại mà cứ lấy mấy loại đầu tiên thì ví dụ chẳng liên
     * quan gì tới điều đang hỏi.
     */
    private static List<EdgeLabel> closest(Schema schema, Set<String> question) {
        ToLongFunction<EdgeLabel> score = label -> 3 * same(question, spoken(label))
                + same(question, spoken(label.sourceLabel()))
                + same(question, spoken(label.targetLabel()));
        List<EdgeLabel> labels = schema.edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .sorted(Comparator.comparingLong(score).reversed())
                .limit(EDGES)
                .toList();
        // Loại kém hợp hẳn thì bỏ, để mô hình đỡ phải đọc và đỡ bị kéo sang chuyện khác.
        return labels.stream()
                .filter(label -> 2 * score.applyAsLong(label) >= score.applyAsLong(labels.getFirst()))
                .toList();
    }

    private static long same(Set<String> question, String name) {
        return WordTokenizer.of(name).stream().filter(question::contains).count();
    }

    private void vertex(VertexLabel label) {
        add("Có bao nhiêu " + spoken(label), "MATCH (a:%s) RETURN count(a)".formatted(quoted(label)));
        Property called = name(label);
        if (called != null) {
            add(
                    "%s có những quan hệ nào".formatted(value(label, called)),
                    "MATCH (a:%s)-[r]-(b) WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                            .formatted(quoted(label), quoted(called.name()), literal(label, called)));
        }
        for (Property property : label.properties()) {
            if (property.dataType() != DataType.TEXT || label.primaryKeys().contains(property.name())) {
                continue;
            }
            add(
                    "Những %s có %s là %s".formatted(spoken(label), spoken(property.name()), value(label, property)),
                    "MATCH (a:%s) WHERE search(a.%s, '%s') RETURN a LIMIT 100"
                            .formatted(quoted(label), quoted(property.name()), literal(label, property)));
            break;
        }
        label.properties().stream()
                .filter(property -> NUMBERS.contains(property.dataType()))
                .findFirst()
                .ifPresent(property -> {
                    String all = "MATCH (a:%s)".formatted(quoted(label));
                    String key = quoted(property.name());
                    add(
                            "Những %s có %s trên 10".formatted(spoken(label), spoken(property.name())),
                            "%s WHERE a.%s > 10 RETURN a LIMIT 100".formatted(all, key));
                    add(
                            "%s nào có %s lớn nhất".formatted(spoken(label), spoken(property.name())),
                            "%1$s WHERE a.%2$s IS NOT NULL RETURN a ORDER BY a.%2$s DESC LIMIT 1".formatted(all, key));
                });
    }

    private void missing(EdgeLabel label) {
        add(
                "%s nào không %s %s nào"
                        .formatted(spoken(label.sourceLabel()), spoken(label), spoken(label.targetLabel())),
                "MATCH (a:%s) WHERE NOT (a)-[:%s]->() RETURN a LIMIT 100"
                        .formatted(quoted(label.sourceLabel()), quoted(label)));
    }

    /** Hỏi theo tháng. Để mô hình tự nghĩ thì nó hay so sánh bằng với ngày đầu tháng. */
    private void dated(List<EdgeLabel> edges) {
        for (EdgeLabel edge : edges) {
            Property date = date(edge);
            if (date == null) {
                continue;
            }
            add(
                    "%s %s %s trong tháng 2 năm 2025"
                            .formatted(spoken(edge.sourceLabel()), spoken(edge), spoken(edge.targetLabel())),
                    "MATCH (a:%s)-[r:%s]->(b:%s) WHERE %s RETURN a, r, b LIMIT 100"
                            .formatted(
                                    quoted(edge.sourceLabel()),
                                    quoted(edge),
                                    quoted(edge.targetLabel()),
                                    february("r", date)));
            return;
        }
        edges.stream()
                .map(edge -> schema.vertexLabel(edge.sourceLabel()))
                .filter(label -> date(label) != null)
                .findFirst()
                .ifPresent(label -> add(
                        "Có bao nhiêu %s trong tháng 2 năm 2025, tính theo %s"
                                .formatted(spoken(label), spoken(date(label).name())),
                        "MATCH (a:%s) WHERE %s RETURN count(a)".formatted(quoted(label), february("a", date(label)))));
    }

    private static Property date(Label label) {
        return label.properties().stream()
                .filter(property -> property.dataType() == DataType.DATE)
                .findFirst()
                .orElse(null);
    }

    private static String february(String variable, Property date) {
        return "%1$s.%2$s >= '2025-02-01' AND %1$s.%2$s < '2025-03-01'".formatted(variable, quoted(date.name()));
    }

    /**
     * Số loại cạnh chạm vào một loại đỉnh. Loại được nối nhiều nhất thường là thứ người ta hỏi tới, như người chứ không
     * phải số tài khoản.
     */
    private long ties(String vertexLabel) {
        return schema.edgeLabels().stream()
                .filter(edge -> vertexLabel.equals(edge.sourceLabel()) || vertexLabel.equals(edge.targetLabel()))
                .count();
    }

    /** Hỏi "ai chuyển tiền cho ai" mà cạnh lại nối hai tài khoản, thì phải đi qua tài khoản để tới người. */
    private void through(EdgeLabel edge) {
        String middle = edge.sourceLabel();
        if (middle == null || !middle.equals(edge.targetLabel())) {
            return;
        }
        schema.edgeLabels().stream()
                .filter(link -> middle.equals(link.sourceLabel()) != middle.equals(link.targetLabel()))
                .max(Comparator.comparingLong(link -> ties(other(link, middle))))
                .filter(link -> ties(other(link, middle)) > ties(middle))
                .ifPresent(link -> {
                    VertexLabel owner = schema.vertexLabel(other(link, middle));
                    Property name = name(owner);
                    if (name == null) {
                        return;
                    }
                    boolean out = middle.equals(link.sourceLabel());
                    String pattern = "MATCH (a:%1$s)%3$s[:%2$s]%4$s(x:%5$s)-[r:%6$s]->(y:%5$s)%7$s[:%2$s]%8$s(b:%1$s)"
                            .formatted(
                                    quoted(owner),
                                    quoted(link),
                                    out ? "<-" : "-",
                                    out ? "-" : "->",
                                    quoted(middle),
                                    quoted(edge),
                                    out ? "-" : "<-",
                                    out ? "->" : "-");
                    String where = "%s WHERE search(%s.%s, '%s') RETURN a, r, b LIMIT 100";
                    add(
                            "%s nào %s %s".formatted(spoken(owner), spoken(edge), value(owner, name)),
                            where.formatted(pattern, "b", quoted(name.name()), literal(owner, name)));
                    add(
                            "%s %s những %s nào".formatted(value(owner, name), spoken(edge), spoken(owner)),
                            where.formatted(pattern, "a", quoted(name.name()), literal(owner, name)));
                });
    }

    private static String other(EdgeLabel link, String end) {
        return end.equals(link.sourceLabel()) ? link.targetLabel() : link.sourceLabel();
    }

    /** Hai quan hệ của cùng một đỉnh. Thiếu ví dụ thì mô hình hay viết thành hai đỉnh khác nhau. */
    private void combined(List<EdgeLabel> closest) {
        List<EdgeLabel> edges = closest.stream()
                .sorted(Comparator.comparingLong((EdgeLabel edge) -> ties(edge.targetLabel()))
                        .reversed())
                .toList();
        for (EdgeLabel one : edges) {
            for (EdgeLabel two : edges) {
                if (one == two || !one.sourceLabel().equals(two.sourceLabel())) {
                    continue;
                }
                VertexLabel first = schema.vertexLabel(one.targetLabel());
                VertexLabel second = schema.vertexLabel(two.targetLabel());
                Property name = name(first);
                Property other = name(second);
                if (name == null || other == null) {
                    continue;
                }
                String from = spoken(one.sourceLabel());
                String pattern = "MATCH (a:%s)-[:%s]->(b:%s), (a)-[:%s]->(c:%s) WHERE "
                        .formatted(quoted(one.sourceLabel()), quoted(one), quoted(first), quoted(two), quoted(second));
                String where = "search(c.%s, '%s')".formatted(quoted(other.name()), literal(second, other));
                add(
                        "%s nào %s %s và %s %s"
                                .formatted(from, spoken(one), value(first, name), spoken(two), value(second, other)),
                        "%ssearch(b.%s, '%s') AND %s RETURN a LIMIT 100"
                                .formatted(pattern, quoted(name.name()), literal(first, name), where));
                add(
                        "%s nào có nhiều %s nhất, chỉ tính %s %s %s"
                                .formatted(spoken(first), from, from, spoken(two), value(second, other)),
                        "%s%s RETURN b, count(DISTINCT a) AS số_lượng ORDER BY số_lượng DESC LIMIT 1"
                                .formatted(pattern, where));
                return;
            }
        }
    }

    /** Không có ai ở đầu kia, khi hai đầu cùng một loại. */
    private void alone(EdgeLabel label) {
        add(
                "%s nào không có ai %s mình".formatted(spoken(label.targetLabel()), spoken(label)),
                "MATCH (b:%s) WHERE NOT ()-[:%s]->(b) RETURN b LIMIT 100"
                        .formatted(quoted(label.targetLabel()), quoted(label)));
    }

    private void edge(EdgeLabel label) {
        VertexLabel from = schema.vertexLabel(label.sourceLabel());
        VertexLabel to = schema.vertexLabel(label.targetLabel());
        Property name = name(to);
        String pattern = "MATCH (a:%s)-[r:%s]->(b:%s)".formatted(quoted(from), quoted(label), quoted(to));
        if (name != null) {
            add(
                    "%s nào %s %s".formatted(spoken(from), spoken(label), value(to, name)),
                    "%s WHERE search(b.%s, '%s') RETURN a, r, b LIMIT 100"
                            .formatted(pattern, quoted(name.name()), literal(to, name)));
            Property called = name(from);
            if (called != null && !from.equals(to)) {
                add(
                        "%s %s %s nào".formatted(value(from, called), spoken(label), spoken(to)),
                        "%s WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                                .formatted(pattern, quoted(called.name()), literal(from, called)));
            }
            add(
                    "Mỗi %s có bao nhiêu %s".formatted(spoken(to), spoken(from)),
                    "%s RETURN b.%s, count(a) AS số_lượng ORDER BY số_lượng DESC LIMIT 100"
                            .formatted(pattern, quoted(name.name())));
            add(
                    "%s nào có nhiều %s nhất".formatted(spoken(to), spoken(from)),
                    "%s RETURN b, count(DISTINCT a) AS số_lượng ORDER BY số_lượng DESC LIMIT 1".formatted(pattern));
            // Hai đầu cùng một loại thì tên loại không cho biết chiều, phải có ví dụ cho cả hai.
            if (from.equals(to)) {
                alone(label);
                add(
                        "%s nào %s nhiều %s nhất".formatted(spoken(from), spoken(label), spoken(to)),
                        "%s RETURN a, count(DISTINCT b) AS số_lượng ORDER BY số_lượng DESC LIMIT 1".formatted(pattern));
                add(
                        "%s %s những ai".formatted(value(to, name), spoken(label)),
                        "%s WHERE search(a.%s, '%s') RETURN a, r, b LIMIT 100"
                                .formatted(pattern, quoted(name.name()), literal(to, name)));
            }
        }
        label.properties().stream()
                .filter(property -> property.dataType() == DataType.TEXT)
                .findFirst()
                .ifPresent(property -> add(
                        "%s %s với %s là %s"
                                .formatted(
                                        spoken(from), spoken(label), spoken(property.name()), value(label, property)),
                        "%s WHERE search(r.%s, '%s') RETURN a, r, b LIMIT 100"
                                .formatted(pattern, quoted(property.name()), literal(label, property))));
    }

    private void add(String question, String query) {
        lines.add("// " + question + "?\n" + query);
    }

    /** Tên loại cạnh đọc như lời nói, vì người ta hỏi "làm ở" chứ không hỏi "làm_ở". */
    private static String spoken(Label label) {
        return spoken(label.name());
    }

    private static String spoken(String name) {
        return name.replace('_', ' ');
    }

    /** Thuộc tính người ta hay dùng để gọi tên một đỉnh: cái được chọn để hiện tên, rồi tới khóa chính. */
    private static Property name(VertexLabel label) {
        List<Property> texts = label.properties().stream()
                .filter(property -> property.dataType() == DataType.TEXT)
                .toList();
        List<String> shown = label.displayFields();
        return texts.stream()
                .filter(property -> shown.contains(property.name()))
                .findFirst()
                .or(() -> texts.stream()
                        .filter(property -> label.primaryKeys().contains(property.name()))
                        .findFirst())
                .orElse(texts.isEmpty() ? null : texts.getFirst());
    }

    private String value(Label label, Property property) {
        List<String> values = samples.getOrDefault(label.name(), Map.of()).getOrDefault(property.name(), List.of());
        return values.isEmpty() ? "…" : values.getFirst();
    }

    private String literal(Label label, Property property) {
        return QuotedNames.escape(value(label, property));
    }

    private static String quoted(Label label) {
        return quoted(label.name());
    }

    private static String quoted(String name) {
        return QuotedNames.quote(name);
    }
}

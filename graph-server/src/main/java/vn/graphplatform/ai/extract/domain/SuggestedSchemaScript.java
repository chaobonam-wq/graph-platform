package vn.graphplatform.ai.extract.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import vn.graphplatform.ai.extract.domain.SuggestedSchema.Field;
import vn.graphplatform.ai.extract.domain.SuggestedSchema.Kind;
import vn.graphplatform.ai.extract.domain.SuggestedSchema.Link;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/** Viết câu lệnh schema từ những gì mô hình đã điền, bỏ qua những loại đồ thị đã có. */
public final class SuggestedSchemaScript {
    private static final Map<String, String> TYPES = Map.of(
            "TEXT", "asText",
            "INT", "asInt",
            "LONG", "asLong",
            "DOUBLE", "asDouble",
            "BOOLEAN", "asBoolean",
            "DATE", "asDate");

    /** Một loại sẽ được thêm. {@code from} và {@code to} chỉ có với loại cạnh. */
    public record Added(String name, String from, String to, List<String> properties) {}

    private final Set<String> knownVertices;
    private final Set<String> knownEdges;
    /** Tên thuộc tính → kiểu của nó, theo tên hàm trong câu lệnh schema. */
    private final Map<String, String> properties = new LinkedHashMap<>();

    private final List<String> labels = new ArrayList<>();
    private final List<Added> vertices = new ArrayList<>();
    private final List<Added> edges = new ArrayList<>();

    public SuggestedSchemaScript(SuggestedSchema suggested, Schema schema) {
        this.knownVertices =
                schema.vertexLabels().stream().map(Label::name).collect(Collectors.toCollection(HashSet::new));
        this.knownEdges = schema.edgeLabels().stream().map(Label::name).collect(Collectors.toCollection(HashSet::new));
        orEmpty(suggested.vertices()).forEach(this::addVertexLabel);
        orEmpty(suggested.edges()).forEach(this::addEdgeLabel);
    }

    /** Rỗng nếu không có loại nào mới. */
    public String text() {
        if (labels.isEmpty()) {
            return "";
        }
        return properties.entrySet().stream()
                        .map(entry -> "schema.propertyKey(" + quote(entry.getKey()) + ")." + entry.getValue()
                                + "().ifNotExist().create();")
                        .collect(Collectors.joining("\n"))
                + "\n\n" + String.join("\n", labels) + "\n";
    }

    public List<Added> vertices() {
        return vertices;
    }

    public List<Added> edges() {
        return edges;
    }

    private void addVertexLabel(Kind kind) {
        String name = clean(kind.name());
        if (name.isEmpty() || !knownVertices.add(name)) {
            return;
        }
        String key = clean(kind.key());
        List<String> fields = addProperties(kind.fields());
        if (!key.isEmpty() && !fields.contains(key)) {
            fields.addFirst(key);
            properties.putIfAbsent(key, "asText");
        }
        // Văn bản ít khi nói đủ mọi thuộc tính, nên ngoài khóa ra thì cái nào cũng được để trống.
        List<String> optional =
                fields.stream().filter(field -> !field.equals(key)).toList();
        labels.add("schema.vertexLabel(" + quote(name) + ")"
                + (key.isEmpty() ? ".useAutomaticId()" : "")
                + call("properties", fields)
                + (key.isEmpty() ? "" : call("primaryKeys", List.of(key)))
                + call("nullableKeys", optional)
                + ".ifNotExist().create();");
        vertices.add(new Added(name, null, null, List.copyOf(fields)));
    }

    private void addEdgeLabel(Link link) {
        String name = clean(link.name());
        if (name.isEmpty() || !knownEdges.add(name)) {
            return;
        }
        String from = clean(link.from());
        String to = clean(link.to());
        List<String> fields = addProperties(link.fields());
        labels.add("schema.edgeLabel(" + quote(name) + ")"
                + call("link", List.of(from, to))
                + call("properties", fields)
                + call("nullableKeys", fields)
                + ".ifNotExist().create();");
        edges.add(new Added(name, from, to, List.copyOf(fields)));
    }

    /**
     * Nhớ kiểu của các thuộc tính này và trả về tên của chúng. Một tên chỉ có một kiểu trong cả đồ thị, gặp kiểu khác
     * nhau thì dùng chữ.
     */
    private List<String> addProperties(List<Field> fields) {
        List<String> names = new ArrayList<>();
        for (Field field : orEmpty(fields)) {
            String name = clean(field.name());
            if (name.isEmpty() || names.contains(name)) {
                continue;
            }
            names.add(name);
            properties.merge(name, typeOf(field), (old, now) -> old.equals(now) ? old : "asText");
        }
        return names;
    }

    private static String typeOf(Field field) {
        return Optional.ofNullable(field.type())
                .map(text -> TYPES.get(text.strip().toUpperCase(Locale.ROOT)))
                .orElse("asText");
    }

    /** Bỏ những ký tự mà tên trong schema không được có. */
    private static String clean(String name) {
        return name == null
                ? ""
                : name.strip().replaceAll("[\\s/\\\\?#%&;,'\"`~]+", "_").replaceAll("^_+|_+$", "");
    }

    /** Một lệnh nối thêm vào câu. Không có gì để đưa vào thì không viết lệnh đó. */
    private static String call(String method, List<String> arguments) {
        if (arguments.isEmpty()) {
            return "";
        }
        return arguments.stream()
                .map(SuggestedSchemaScript::quote)
                .collect(Collectors.joining(", ", "." + method + "(", ")"));
    }

    private static String quote(String text) {
        return "'" + text + "'";
    }

    private static <T> List<T> orEmpty(List<T> items) {
        return items == null ? List.of() : items;
    }
}

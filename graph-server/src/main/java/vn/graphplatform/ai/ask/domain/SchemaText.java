package vn.graphplatform.ai.ask.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;

/** Viết schema thành chữ cho mô hình đọc. Ngắn hơn JSON nhiều lần, mà nói đủ những gì cần để viết câu truy vấn. */
public final class SchemaText {
    private static final int LONGEST = 60_000;

    private SchemaText() {}

    public static String write(Schema schema) {
        return write(schema, Map.of());
    }

    /** @param samples tên loại, rồi tên thuộc tính, rồi vài giá trị có thật */
    public static String write(Schema schema, Map<String, Map<String, List<String>>> samples) {
        List<String> lines = new ArrayList<>();
        lines.add("Loại đỉnh:");
        schema.vertexLabels()
                .forEach(label -> lines.add("- " + label.name() + " (" + id(label) + ")" + properties(label, samples)));
        if (schema.vertexLabels().isEmpty()) {
            lines.add("(chưa có loại nào)");
        }
        lines.add("Loại cạnh:");
        List<EdgeLabel> edges = schema.edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .toList();
        edges.forEach(label -> lines.add("- " + label.name() + ": " + label.sourceLabel() + " -> " + label.targetLabel()
                + direction(label) + (label.parentLabel() == null ? "" : ", là loại con của " + label.parentLabel())
                + properties(label, samples)));
        if (edges.isEmpty()) {
            lines.add("(chưa có loại nào)");
        }
        String text = String.join("\n", lines);
        return text.length() <= LONGEST
                ? text
                : text.substring(0, text.lastIndexOf('\n', LONGEST)) + "\n(còn nữa nhưng quá dài nên không ghi hết)";
    }

    private static String id(VertexLabel label) {
        return switch (label.idStrategy()) {
            case PRIMARY_KEY -> "khóa chính: " + String.join(", ", label.primaryKeys());
            case CUSTOMIZE_STRING -> "ID là chữ, do người dùng đặt";
            case CUSTOMIZE_NUMBER -> "ID là số, do người dùng đặt";
            case CUSTOMIZE_UUID -> "ID là UUID, do người dùng đặt";
            case AUTOMATIC -> "ID do máy chủ tự sinh";
        };
    }

    /** Hai đầu cùng một loại thì tên loại không cho biết chiều, nên phải nói rõ ai đứng bên nào của mũi tên. */
    private static String direction(EdgeLabel label) {
        return label.sourceLabel().equals(label.targetLabel())
                ? " (\"A %s B\" là (A)-[:%s]->(B))".formatted(label.name().replace('_', ' '), label.name())
                : "";
    }

    private static String properties(Label label, Map<String, Map<String, List<String>>> samples) {
        if (label.properties().isEmpty()) {
            return "";
        }
        return ". Thuộc tính: "
                + label.properties().stream()
                        .map(property -> property.name() + " " + type(property) + indexed(label, property)
                                + examples(samples.getOrDefault(label.name(), Map.of())
                                        .getOrDefault(property.name(), List.of())))
                        .collect(Collectors.joining(", "));
    }

    private static String examples(List<String> values) {
        return values.isEmpty() ? "" : " (ví dụ: " + String.join("; ", values) + ")";
    }

    private static String type(Property property) {
        return switch (property.cardinality()) {
            case SINGLE -> property.dataType().name();
            case LIST -> "danh sách " + property.dataType();
            case SET -> "tập hợp " + property.dataType();
        };
    }

    /** Mô hình biết chỗ nào có chỉ mục thì viết được câu chạy nhanh, và biết lúc nào tìm theo từ được. */
    private static String indexed(Label label, Property property) {
        boolean search = false;
        boolean other = false;
        for (Index index : label.propertyIndexes()) {
            if (index.status() != Status.CREATED || !index.fields().getFirst().equals(property.name())) {
                continue;
            }
            if (index.type() == Index.Type.SEARCH) {
                search = true;
            } else {
                other = true;
            }
        }
        if (search) {
            return " [có chỉ mục tìm theo từ]";
        }
        return other ? " [có chỉ mục]" : "";
    }
}

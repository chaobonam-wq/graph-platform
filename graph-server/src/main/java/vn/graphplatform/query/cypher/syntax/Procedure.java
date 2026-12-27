package vn.graphplatform.query.cypher.syntax;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/** Những thủ tục có sẵn, gọi bằng {@code CALL tên()}. Mỗi thủ tục cho ra một cột, mỗi dòng một tên. */
public enum Procedure {
    LABELS("db.labels", "label", schema -> schema.vertexLabels().stream().map(VertexLabel::name)),
    TYPES(
            "db.relationshipTypes",
            "relationshipType",
            schema -> schema.edgeLabels().stream().map(EdgeLabel::name)),
    PROPERTIES(
            "db.propertyKeys",
            "propertyKey",
            schema -> schema.properties().stream().map(PropertyKey::name));

    private final String title;
    private final String column;
    private final Function<Schema, Stream<String>> names;

    Procedure(String title, String column, Function<Schema, Stream<String>> names) {
        this.title = title;
        this.column = column;
        this.names = names;
    }

    String title() {
        return title;
    }

    String column() {
        return column;
    }

    public List<String> names(Schema schema) {
        return names.apply(schema).toList();
    }

    /** Tên mọi thủ tục, để liệt kê trong câu báo lỗi. */
    static String titles() {
        return Arrays.stream(values()).map(Procedure::title).collect(Collectors.joining(", "));
    }

    static Optional<Procedure> find(String title) {
        return Arrays.stream(values())
                .filter(procedure -> procedure.title.equalsIgnoreCase(title))
                .findFirst();
    }
}

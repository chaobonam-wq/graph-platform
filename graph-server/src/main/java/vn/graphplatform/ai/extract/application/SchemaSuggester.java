package vn.graphplatform.ai.extract.application;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.extract.domain.SuggestedSchema;
import vn.graphplatform.ai.extract.domain.SuggestedSchemaScript;
import vn.graphplatform.ai.extract.domain.SuggestedSchemaScript.Added;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Request;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.error.DomainException;

/**
 * Nhờ mô hình đọc văn bản mẫu và gợi ý schema. Mô hình chỉ điền vào mẫu có sẵn, câu lệnh schema do chương trình viết
 * ra, nên mô hình nhỏ cũng dùng được. Câu lệnh không được chạy ở đây: người dùng sửa rồi tự chạy.
 */
@Component
public class SchemaSuggester {
    /** Schema chỉ cần vài đoạn mẫu, lấy rải đều trong văn bản. */
    private static final int SAMPLES = 12;

    /**
     * @param problem vì sao câu lệnh này chưa chạy được, null nếu chạy được
     * @param vertices những gì câu lệnh sẽ thêm, để vẽ ra cho người không đọc được câu lệnh
     */
    public record Suggestion(String script, String problem, List<Added> vertices, List<Added> edges) {}

    private final AiGateway aiGateway;
    private final AiOptions options;
    private final SchemaCatalog schemas;

    SchemaSuggester(AiGateway aiGateway, AiOptions options, SchemaCatalog schemas) {
        this.aiGateway = aiGateway;
        this.options = options;
        this.schemas = schemas;
    }

    public Suggestion suggest(Graph graph, List<String> parts, String note) {
        Schema schema = schemas.seen(graph);
        StringBuilder ask = new StringBuilder();
        if (!schema.vertexLabels().isEmpty()) {
            ask.append(known(schema)).append("\n\n");
        }
        if (note != null && !note.isBlank()) {
            ask.append("Lời dặn thêm của người dùng: ").append(note.strip()).append("\n\n");
        }
        int step = Math.max(1, (parts.size() + SAMPLES - 1) / SAMPLES);
        for (int i = 0; i < parts.size(); i += step) {
            ask.append("<văn_bản>\n")
                    .append(parts.get(i).replace("</văn_bản", "< /văn_bản"))
                    .append("\n</văn_bản>\n");
        }
        SuggestedSchema suggested = aiGateway.fill(
                new Request(ModelPurpose.EXTRACT, Sends.DATA, options.prompt(Prompt.SCHEMA), ask.toString()),
                SuggestedSchema.class);
        SuggestedSchemaScript script = new SuggestedSchemaScript(suggested, schema);
        return new Suggestion(script.text(), problemOf(graph, script), script.vertices(), script.edges());
    }

    /** Vì sao câu lệnh chưa chạy được, null nếu chạy được. */
    private String problemOf(Graph graph, SuggestedSchemaScript script) {
        if (script.text().isEmpty()) {
            return "AI không thấy loại nào mới trong văn bản này. Cấu trúc hiện có có thể đã đủ dùng";
        }
        try {
            schemas.check(graph, script.text());
            return null;
        } catch (DomainException e) {
            return e.getMessage();
        }
    }

    /** Viết gọn những loại đã có. Đưa cả schema đầy đủ thì mô hình nhỏ chỉ chép lại nó, không tìm loại mới nữa. */
    private static String known(Schema schema) {
        String vertices = schema.vertexLabels().stream()
                .map(label -> label.name() + " (" + names(label) + ")")
                .collect(Collectors.joining("; "));
        String edges = schema.edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .map(label -> label.name() + " (" + label.sourceLabel() + " -> " + label.targetLabel() + ")")
                .collect(Collectors.joining("; "));
        return "Đồ thị đã có sẵn những loại này, đừng ghi lại:\nLoại đỉnh: " + vertices
                + (edges.isEmpty() ? "" : "\nLoại cạnh: " + edges);
    }

    private static String names(Label label) {
        return label.properties().stream().map(Property::name).collect(Collectors.joining(", "));
    }
}

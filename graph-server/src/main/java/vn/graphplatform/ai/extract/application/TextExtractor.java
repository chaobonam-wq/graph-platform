package vn.graphplatform.ai.extract.application;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.ask.application.ValueSamples;
import vn.graphplatform.ai.ask.domain.SchemaText;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Request;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Schema;

/** Nhờ mô hình đọc vài đoạn văn bản cùng lúc, và trả về đỉnh, cạnh tìm thấy ở từng đoạn. */
@Component
class TextExtractor {
    private final AiGateway aiGateway;
    private final AiOptions options;
    private final ValueSamples samples;

    TextExtractor(AiGateway aiGateway, AiOptions options, ValueSamples samples) {
        this.aiGateway = aiGateway;
        this.options = options;
        this.samples = samples;
    }

    /** Lời dặn dùng chung cho mọi đoạn: phải làm gì, và đồ thị có những loại nào. */
    String instructions(Graph graph, Schema schema) {
        return options.prompt(Prompt.EXTRACT) + "\n\n# Schema của đồ thị\n\n"
                + SchemaText.write(schema, samples.of(graph));
    }

    /** @param reminder những gì cần nhắc thêm trước mỗi đoạn */
    List<ExtractionResult> read(List<String> parts, String instructions, String reminder) throws InterruptedException {
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<ExtractionResult>> answers = parts.stream()
                    .map(part -> request(part, instructions, reminder))
                    .map(request ->
                            pool.submit(CurrentUser.carry(() -> aiGateway.fill(request, ExtractionResult.class))))
                    .toList();
            List<ExtractionResult> found = new ArrayList<>();
            for (Future<ExtractionResult> answer : answers) {
                found.add(answer.get());
            }
            return found;
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException known ? known : new IllegalStateException(e.getCause());
        }
    }

    private static Request request(String part, String instructions, String reminder) {
        // Văn bản không được tự đóng thẻ rồi viết tiếp lời dặn của riêng nó.
        String text = part.replace("</văn_bản", "< /văn_bản");
        return new Request(
                ModelPurpose.EXTRACT, Sends.DATA, instructions, reminder + "<văn_bản>\n" + text + "\n</văn_bản>");
    }
}

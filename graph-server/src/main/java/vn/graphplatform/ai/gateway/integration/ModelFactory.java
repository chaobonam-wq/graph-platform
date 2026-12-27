package vn.graphplatform.ai.gateway.integration;

import com.anthropic.models.messages.OutputConfig;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.springframework.ai.anthropic.AnthropicCacheOptions;
import org.springframework.ai.anthropic.AnthropicCacheStrategy;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.observation.ChatModelMeterObservationHandler;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.observation.EmbeddingModelMeterObservationHandler;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.domain.ModelSetting;
import vn.graphplatform.ai.gateway.domain.Provider;

/**
 * Tạo đối tượng Spring AI cho từng mô hình. Cấu hình nằm trong cơ sở dữ liệu và đổi được lúc đang chạy, nên không dùng
 * cách khai báo sẵn trong application.properties của Spring AI.
 */
@Configuration
class ModelFactory {
    private static final int RETRIES = 2;
    /** API của Anthropic bắt buộc nói trước độ dài tối đa của câu trả lời, tính bằng token và gồm cả phần suy nghĩ. */
    private static final int LONGEST_ANSWER = 16_000;

    private final ModelSettings settings;
    private final ObservationRegistry observations;
    private final Duration timeout;
    private final Map<ModelSetting, ChatModel> chats = new ConcurrentHashMap<>();
    private final Map<ModelSetting, EmbeddingModel> embeddings = new ConcurrentHashMap<>();
    /** Những dịch vụ chỉ hiểu yêu cầu đơn giản nhất. */
    private final Set<ModelSetting> simpleOnly = ConcurrentHashMap.newKeySet();

    ModelFactory(
            ModelSettings settings,
            ObservationRegistry observations,
            @Value("${graph.ai.timeout:5m}") Duration timeout) {
        this.settings = settings;
        this.observations = observations;
        this.timeout = timeout;
    }

    /** Đếm token đã dùng, xem được ở /actuator/prometheus. */
    @Bean
    static ChatModelMeterObservationHandler chatTokens(MeterRegistry meters) {
        return new ChatModelMeterObservationHandler(meters);
    }

    @Bean
    static EmbeddingModelMeterObservationHandler embeddingTokens(MeterRegistry meters) {
        return new EmbeddingModelMeterObservationHandler(meters);
    }

    ChatModel chat(ModelSetting setting) {
        return kept(
                chats,
                setting,
                _ -> setting.provider() == Provider.ANTHROPIC
                        ? AnthropicChatModel.builder()
                                .options((AnthropicChatOptions) options(setting, null, true))
                                .observationRegistry(observations)
                                .build()
                        : OpenAiChatModel.builder()
                                .options((OpenAiChatOptions) options(setting, null, true))
                                .observationRegistry(observations)
                                .build());
    }

    EmbeddingModel embedding(ModelSetting setting) {
        return kept(
                embeddings,
                setting,
                _ -> OpenAiEmbeddingModel.builder()
                        .options(embeddingOptions(setting))
                        .observationRegistry(observations)
                        .build());
    }

    EmbeddingRequest embeddingRequest(ModelSetting setting, List<String> texts) {
        return new EmbeddingRequest(texts, embeddingOptions(setting));
    }

    boolean simpleOnly(ModelSetting setting) {
        return simpleOnly.contains(setting);
    }

    void rememberSimpleOnly(ModelSetting setting) {
        simpleOnly.add(setting);
    }

    /**
     * @param schema mẫu JSON mà câu trả lời phải theo, null là trả lời tự do
     * @param simple bỏ mọi tùy chọn mà không phải dịch vụ nào cũng hiểu
     */
    ChatOptions options(ModelSetting setting, String schema, boolean simple) {
        if (setting.provider() == Provider.ANTHROPIC) {
            AnthropicChatOptions.Builder options = AnthropicChatOptions.builder()
                    .baseUrl(setting.baseUrl())
                    .apiKey(settings.key(setting))
                    .model(setting.model())
                    .timeout(timeout)
                    .maxRetries(RETRIES)
                    .maxTokens(LONGEST_ANSWER);
            if (simple) {
                return options.build();
            }
            // Lời dặn và schema giống nhau giữa các câu hỏi, nên để dịch vụ nhớ lại cho rẻ và nhanh hơn.
            options.effort(OutputConfig.Effort.MEDIUM)
                    .cacheOptions(AnthropicCacheOptions.builder()
                            .strategy(AnthropicCacheStrategy.SYSTEM_ONLY)
                            .build());
            if (schema != null) {
                options.outputSchema(schema);
            }
            return options.build();
        }
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
                .baseUrl(setting.baseUrl())
                .apiKey(settings.key(setting))
                .model(setting.model())
                .timeout(timeout)
                .maxRetries(RETRIES);
        // Mô hình nhỏ chạy trên máy mình viết ổn định hơn hẳn khi không để nó chọn ngẫu nhiên.
        if (setting.provider() == Provider.OLLAMA) {
            options.temperature(0.0);
        }
        if (simple) {
            return options.build();
        }
        // Mô hình chạy bằng CPU viết vài chữ mỗi giây, để nó suy nghĩ thành lời trước khi trả lời thì người hỏi phải
        // chờ nhiều phút.
        if (setting.provider() == Provider.OLLAMA) {
            options.reasoningEffort("none");
        }
        options.streamUsage(true);
        if (schema != null) {
            options.outputSchema(schema);
        }
        return options.build();
    }

    private OpenAiEmbeddingOptions embeddingOptions(ModelSetting setting) {
        return OpenAiEmbeddingOptions.builder()
                .baseUrl(setting.baseUrl())
                .apiKey(settings.key(setting))
                .model(setting.model())
                .timeout(timeout)
                .maxRetries(RETRIES)
                .build();
    }

    /** Mỗi đối tượng có sẵn các kết nối nên dùng đi dùng lại. Cấu hình đổi thì tạo cái mới, bỏ cái cũ. */
    private <T> T kept(Map<ModelSetting, T> all, ModelSetting setting, Function<ModelSetting, T> create) {
        all.keySet().removeIf(old -> old.purpose() == setting.purpose() && !old.equals(setting));
        simpleOnly.removeIf(old -> old.purpose() == setting.purpose() && !old.equals(setting));
        return all.computeIfAbsent(setting, create);
    }
}

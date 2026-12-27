package vn.graphplatform.ai.gateway.integration;

import static vn.graphplatform.shared.error.DomainException.busy;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.embedding.Embedding;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.ModelSetting;
import vn.graphplatform.ai.gateway.domain.Provider;

/** Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây. */
@Component
public class AiGateway {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int TRIES = 2;
    private static final int PATIENCE = 20;
    private static final int LONGEST_VECTOR = 4096;

    /** Thứ được gửi đi. Mỗi thứ quản trị viên phải cho phép riêng. */
    public enum Sends {
        /** Câu hỏi và schema: tên các loại, các thuộc tính. */
        SCHEMA,
        /** Có cả nội dung của tài liệu, của đỉnh và cạnh. */
        DATA
    }

    /** Một lượt hỏi đáp đã qua. */
    public record Turn(String question, String answer) {}

    /**
     * @param instructions lời dặn, nói mô hình phải làm gì
     * @param earlier những lượt hỏi đáp trước đó
     * @param question điều cần trả lời lần này
     */
    public record Request(ModelPurpose purpose, Sends sends, String instructions, List<Turn> earlier, String question) {
        public Request(ModelPurpose purpose, Sends sends, String instructions, String question) {
            this(purpose, sends, instructions, List.of(), question);
        }

        private List<Message> messages(String more) {
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(instructions + more));
            for (Turn turn : earlier) {
                messages.add(new UserMessage(turn.question()));
                messages.add(new AssistantMessage(turn.answer()));
            }
            messages.add(new UserMessage(question));
            return messages;
        }
    }

    /**
     * Kết quả gọi thử.
     *
     * @param dimensions số chiều của vector, null nếu là mô hình viết chữ
     */
    public record Trial(long durationMs, Integer dimensions) {}

    private final ModelSettings settings;
    private final ModelFactory clients;
    private final Semaphore slots;

    /** @param concurrent số yêu cầu gửi cùng lúc tới mọi dịch vụ AI */
    AiGateway(ModelSettings settings, ModelFactory clients, @Value("${graph.ai.concurrent:8}") int concurrent) {
        this.settings = settings;
        this.clients = clients;
        this.slots = new Semaphore(concurrent, true);
    }

    /** Vì sao chưa làm được việc này, hoặc rỗng nếu làm được. */
    public Optional<String> obstacle(ModelPurpose modelPurpose, Sends sends) {
        Optional<ModelSetting> setting = settings.find(modelPurpose);
        if (setting.isEmpty()) {
            return Optional.of("Quản trị viên chưa bật mô hình AI để " + modelPurpose.title());
        }
        if (sends == Sends.DATA && !setting.get().shareData()) {
            return Optional.of("Quản trị viên chưa cho gửi nội dung tài liệu và đồ thị tới mô hình '"
                    + setting.get().model() + "'");
        }
        return Optional.empty();
    }

    /** Báo lỗi nếu chưa làm được việc này. */
    public void check(ModelPurpose modelPurpose, Sends sends) {
        allowed(modelPurpose, sends);
    }

    /**
     * Tên mô hình sẽ làm việc này, hoặc rỗng nếu chưa bật. Với việc tìm theo nghĩa thì tên này cũng cho biết vector là
     * của ai.
     */
    public Optional<String> name(ModelPurpose modelPurpose) {
        return settings.find(modelPurpose).map(ModelSetting::model);
    }

    /** Nên đưa nhiều nhất bao nhiêu ký tự dữ liệu trong một câu hỏi. */
    public int room(ModelPurpose modelPurpose) {
        return settings.find(modelPurpose)
                .map(setting -> setting.provider().room())
                .orElse(0);
    }

    /**
     * Hỏi mô hình và nhận về chữ.
     *
     * @param onText nhận từng phần câu trả lời ngay khi mô hình viết ra; ném lỗi ở đây thì dừng, mô hình cũng thôi viết
     */
    public String write(Request request, Consumer<String> onText) {
        return send(allowed(request.purpose(), request.sends()), request.messages(""), null, onText);
    }

    /** Hỏi mô hình và nhận về một mẫu đã điền đủ các ô. */
    public <T> T fill(Request request, Class<T> form) {
        ModelSetting setting = allowed(request.purpose(), request.sends());
        BeanOutputConverter<T> converter = new BeanOutputConverter<>(form, JSON);
        // Dịch vụ nào không biết bắt mô hình viết đúng mẫu thì vẫn còn lời dặn này.
        List<Message> messages = request.messages("\n\n" + converter.getFormat());
        for (int i = 1; ; i++) {
            String text = send(setting, messages, converter.getJsonSchema(), _ -> {});
            try {
                T filled = converter.convert(text);
                if (filled != null) {
                    return filled;
                }
            } catch (JacksonException e) {
                // Mô hình nhỏ thỉnh thoảng viết thừa một dấu, hỏi lại lần nữa thường là được.
            }
            if (i == TRIES) {
                throw unreachable(
                        "Mô hình '%s' trả lời không đúng mẫu, hãy thử lại hoặc chọn mô hình khác", setting.model());
            }
        }
    }

    /** Vector của một câu hỏi, để so với vector của các đoạn tài liệu. */
    public float[] embedQuestion(String question) {
        ModelSetting setting = allowed(ModelPurpose.EMBEDDING, Sends.DATA);
        return embed(setting, List.of(asQuestion(setting.model(), question))).getFirst();
    }

    /** Qwen3 được huấn luyện để đọc câu hỏi kèm lời chỉ dẫn bằng tiếng Anh, còn đoạn tài liệu thì để nguyên. */
    static String asQuestion(String model, String question) {
        boolean qwen = model.toLowerCase(Locale.ROOT).contains("qwen3-embedding");
        return qwen
                ? "Instruct: Given a web search query, retrieve relevant passages that answer the query\nQuery:"
                        + question
                : question;
    }

    /** Đổi từng đoạn chữ thành một vector có độ dài bằng 1, theo đúng thứ tự gửi vào. */
    public List<float[]> embed(List<String> texts) {
        return embed(allowed(ModelPurpose.EMBEDDING, Sends.DATA), texts);
    }

    /** Gọi thử một cấu hình, kể cả khi chưa bật: chỉ gửi đi một câu viết sẵn, không có dữ liệu nào của người dùng. */
    public Trial trial(ModelSetting draft) {
        long start = System.nanoTime();
        Integer dimensions = null;
        if (draft.purpose() == ModelPurpose.EMBEDDING) {
            dimensions = embed(draft, List.of("xin chào")).getFirst().length;
        } else {
            send(draft, List.of(new UserMessage("Hãy trả lời đúng một từ: OK")), null, _ -> {});
        }
        return new Trial(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), dimensions);
    }

    private ModelSetting allowed(ModelPurpose modelPurpose, Sends sends) {
        obstacle(modelPurpose, sends).ifPresent(reason -> {
            throw conflict("%s", reason);
        });
        return settings.find(modelPurpose).orElseThrow();
    }

    private String send(ModelSetting setting, List<Message> messages, String schema, Consumer<String> onText) {
        return inTurn(() -> {
            if (!clients.simpleOnly(setting)) {
                try {
                    return read(setting, new Prompt(messages, clients.options(setting, schema, false)), onText);
                } catch (RuntimeException e) {
                    if (!ModelErrors.unsupported(e)) {
                        throw ModelErrors.explain(e, setting);
                    }
                }
            }
            try {
                String text = read(setting, new Prompt(messages, clients.options(setting, schema, true)), onText);
                clients.rememberSimpleOnly(setting);
                return text;
            } catch (RuntimeException e) {
                throw ModelErrors.explain(e, setting);
            }
        });
    }

    private String read(ModelSetting setting, Prompt prompt, Consumer<String> onText) {
        StringBuilder all = new StringBuilder();
        ReasoningFilter reasoningFilter = new ReasoningFilter();
        FinishReasonCategory finish = FinishReasonCategory.UNSPECIFIED;
        // Ra khỏi khối này là đóng luồng dữ liệu, nên khi người dùng bỏ đi giữa chừng thì mô hình cũng thôi viết.
        try (Stream<ChatResponse> parts = clients.chat(setting).stream(prompt).toStream()) {
            for (ChatResponse part : (Iterable<ChatResponse>) parts::iterator) {
                Generation result = part.getResult();
                if (result == null) {
                    continue;
                }
                FinishReasonCategory reason = result.getMetadata().getFinishReasonCategory();
                if (reason != FinishReasonCategory.UNSPECIFIED) {
                    finish = reason;
                }
                String text = reasoningFilter.pass(result.getOutput().getText());
                if (text.isEmpty()) {
                    continue;
                }
                all.append(text);
                onText.accept(text);
            }
        }
        switch (finish) {
            case TRUNCATED -> throw unreachable("Mô hình '%s' dừng giữa chừng vì câu trả lời quá dài", setting.model());
            case FILTERED -> throw unreachable("Dịch vụ AI từ chối trả lời câu này theo chính sách nội dung của họ");
            // Dịch vụ theo kiểu OpenAI viết lý do dừng mỗi nơi một kiểu, còn của Anthropic thì lý do lạ nghĩa là câu
            // trả lời hỏng.
            case OTHER -> {
                if (setting.provider() == Provider.ANTHROPIC) {
                    throw unreachable("Mô hình '%s' dừng bất thường, hãy thử lại", setting.model());
                }
            }
            default -> {}
        }
        if (all.toString().isBlank()) {
            throw unreachable("Mô hình '%s' không trả lời gì, hãy thử lại", setting.model());
        }
        return all.toString().strip();
    }

    private List<float[]> embed(ModelSetting setting, List<String> texts) {
        return inTurn(() -> {
            List<Embedding> results;
            try {
                results = clients.embedding(setting)
                        .call(clients.embeddingRequest(setting, texts))
                        .getResults();
            } catch (RuntimeException e) {
                throw ModelErrors.explain(e, setting);
            }
            List<float[]> vectors = results.stream()
                    .sorted(Comparator.comparing(Embedding::getIndex))
                    .map(result -> unit(result.getOutput()))
                    .toList();
            boolean usable = vectors.size() == texts.size()
                    && vectors.stream()
                            .allMatch(vector -> vector.length > 0
                                    && vector.length <= LONGEST_VECTOR
                                    && vector.length == vectors.getFirst().length);
            if (!usable) {
                throw unreachable(
                        "Mô hình '%s' trả về vector không dùng được, hãy kiểm tra xem "
                                + "đây có phải mô hình tạo vector không",
                        setting.model());
            }
            return vectors;
        });
    }

    private static float[] unit(float[] vector) {
        double sum = 0;
        for (float value : vector) {
            sum += (double) value * value;
        }
        double length = Math.sqrt(sum);
        if (length == 0 || !Double.isFinite(length)) {
            return new float[0];
        }
        float[] unit = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            unit[i] = (float) (vector[i] / length);
        }
        return unit;
    }

    private <T> T inTurn(Supplier<T> work) {
        try {
            if (!slots.tryAcquire(PATIENCE, TimeUnit.SECONDS)) {
                throw busy("Đang có quá nhiều yêu cầu tới mô hình AI, hãy thử lại sau ít phút");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng khi đang chờ tới lượt", e);
        }
        try {
            return work.get();
        } finally {
            slots.release();
        }
    }
}

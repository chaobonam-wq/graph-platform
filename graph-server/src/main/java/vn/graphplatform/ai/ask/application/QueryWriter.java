package vn.graphplatform.ai.ask.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import vn.graphplatform.ai.ask.domain.GeneralQuestion;
import vn.graphplatform.ai.ask.domain.LinkedQuestion;
import vn.graphplatform.ai.ask.domain.MisplacedPath;
import vn.graphplatform.ai.ask.domain.OneStepQuestion;
import vn.graphplatform.ai.ask.domain.QuotedNames;
import vn.graphplatform.ai.ask.domain.SchemaExamples;
import vn.graphplatform.ai.ask.domain.SchemaText;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Request;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.api.GraphQueries;
import vn.graphplatform.query.api.GraphQueries.Example;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.shared.text.WordTokenizer;

/**
 * Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời. Câu viết ra chỉ được đọc, và được kiểm tra trước khi đưa cho ai
 * dùng.
 */
@Service
public class QueryWriter {
    private static final int LONGEST_QUESTION = 4_000;
    private static final int LONGEST_QUERY = 10_000;
    private static final int EXAMPLES = 5;
    private static final Pattern FENCED = Pattern.compile("```[\\w-]*\\s*\\n?(.*?)(?:```|$)", Pattern.DOTALL);

    /**
     * Câu vừa viết.
     *
     * @param valid câu đúng cú pháp, đúng schema và chỉ đọc
     * @param error vì sao chưa dùng được, null nếu dùng được
     */
    public record Written(String query, boolean valid, Language language, String error) {}

    /** Lần viết trước bị lỗi gì, để mô hình viết lại. */
    public record Repair(String query, String error) {}

    /**
     * Một câu hỏi đã đọc xong.
     *
     * @param known câu truy vấn máy chủ tự viết được, null nếu phải nhờ mô hình
     * @param request những gì sẽ gửi cho mô hình, null nếu không cần nhờ
     */
    public record Prepared(String known, Request request) {}

    private final AiGateway aiGateway;
    private final AiOptions options;
    private final SchemaCatalog schemas;
    private final GraphQueries queries;
    private final ValueSamples values;
    private final EntityLinker names;

    QueryWriter(
            AiGateway aiGateway,
            AiOptions options,
            SchemaCatalog schemas,
            GraphQueries queries,
            ValueSamples values,
            EntityLinker names) {
        this.aiGateway = aiGateway;
        this.options = options;
        this.schemas = schemas;
        this.queries = queries;
        this.values = values;
        this.names = names;
    }

    /**
     * Đọc câu hỏi. Câu nào máy chủ tự viết được thì viết luôn; còn lại thì soạn sẵn những gì sẽ gửi cho mô hình. Mô
     * hình chỉ biết phần schema mà người đang hỏi được xem, và vài giá trị có thật nếu quản trị viên cho gửi dữ liệu.
     */
    public Prepared prepare(Graph graph, Language language, String question, Repair repair) {
        check(question != null && !question.isBlank(), "Chưa có câu hỏi");
        check(question.length() <= LONGEST_QUESTION, "Câu hỏi dài tối đa %d ký tự", LONGEST_QUESTION);
        check(language == Language.CYPHER || language == Language.GREMLIN, "Chỉ viết được câu Cypher hoặc Gremlin");
        LinkedQuestion reading = names.in(graph, question);
        Schema schema = schemas.seen(graph);
        Optional<String> known = language == Language.CYPHER && repair == null
                ? GeneralQuestion.answer(reading).or(() -> OneStepQuestion.answer(reading, schema))
                : Optional.empty();
        if (known.isPresent()) {
            return new Prepared(known.get(), null);
        }
        boolean shared = aiGateway.obstacle(ModelPurpose.QUERY, Sends.DATA).isEmpty();
        Map<String, Map<String, List<String>>> samples = shared ? values.of(graph) : Map.of();
        String instructions = String.join(
                        "\n\n",
                        options.prompt(Prompt.QUERY),
                        AiOptions.text(language.name().toLowerCase(Locale.ROOT)),
                        "# Schema của đồ thị\n\n" + SchemaText.write(schema, samples),
                        language == Language.CYPHER ? SchemaExamples.write(schema, samples, question) : "")
                .strip();
        StringBuilder ask = new StringBuilder();
        // Câu đã lưu thường chứa tên người, số điện thoại… nên cũng là dữ liệu, chưa được phép thì không gửi.
        List<Example> examples = shared ? examples(graph, language, question) : List.of();
        if (!examples.isEmpty()) {
            ask.append("Vài câu người dùng này đã lưu, có thể tham khảo:\n\n");
            examples.forEach(example -> ask.append("// ")
                    .append(example.name())
                    .append('\n')
                    .append(example.content().strip())
                    .append("\n\n"));
        }
        ask.append("Câu hỏi: ").append(question.strip());
        if (shared && !reading.names().isEmpty()) {
            ask.append("\n\nTên trong câu hỏi, đã tra thấy trong dữ liệu:").append(found(reading));
        }
        if (repair != null) {
            ask.append("\n\nLần trước bạn đã viết:\n")
                    .append(cut(repair.query()))
                    .append("\n\nCâu đó không dùng được. Lỗi: ")
                    .append(cut(repair.error()))
                    .append("\nHãy viết lại cho đúng.");
        }
        return new Prepared(
                null,
                new Request(ModelPurpose.QUERY, shared ? Sends.DATA : Sends.SCHEMA, instructions, ask.toString()));
    }

    /** Mỗi tên một dòng, nói rõ nó nằm ở đâu. Mô hình không phải đoán tên bắt đầu và kết thúc ở chữ nào. */
    private static String found(LinkedQuestion reading) {
        return reading.names().stream()
                .map(name -> "\n- \"" + name.text() + "\" là "
                        + name.vertices().stream()
                                .map(named -> (named.property() == null ? "ID" : named.property()) + " của "
                                        + named.vertex().label())
                                .distinct()
                                .collect(Collectors.joining(", hoặc là ")))
                .collect(Collectors.joining());
    }

    public Written write(Graph graph, Language language, Prepared prepared, Consumer<String> onText) {
        if (prepared.known() != null) {
            onText.accept(prepared.known());
        }
        String query = prepared.known() != null ? prepared.known() : clean(aiGateway.write(prepared.request(), onText));
        if (language == Language.CYPHER) {
            query = QuotedNames.fix(query, schemas.seen(graph));
        }
        String error = null;
        if (query.lines().allMatch(line -> line.isBlank() || line.strip().startsWith("//"))) {
            error = query.replaceAll("(?m)^\\s*//\\s*", "").strip();
            query = "";
        } else if (query.length() > LONGEST_QUERY) {
            error = "Câu truy vấn dài quá %d ký tự".formatted(LONGEST_QUERY);
            query = "";
        } else {
            try {
                query = verified(graph, language, query);
            } catch (DomainException e) {
                // Hết lượt chạy thì không phải lỗi của câu.
                if (e.code() == ErrorCode.BUSY) {
                    throw e;
                }
                error = e.getMessage();
            }
        }
        return new Written(query, error == null, language, error);
    }

    private String verified(Graph graph, Language language, String query) {
        try {
            return queries.verify(graph, new Query(language, query, null)).text();
        } catch (DomainException e) {
            String moved = language == Language.CYPHER ? MisplacedPath.fix(query) : query;
            if (moved.equals(query)) {
                throw e;
            }
            try {
                return queries.verify(graph, new Query(language, moved, null)).text();
            } catch (DomainException _) {
                throw e;
            }
        }
    }

    /** Viết một câu, câu chưa dùng được thì cho mô hình sửa một lần. */
    public Written write(Graph graph, Language language, String question) {
        Written first = write(graph, language, prepare(graph, language, question, null), _ -> {});
        if (first.valid() || first.query().isEmpty()) {
            return first;
        }
        return write(
                graph, language, prepare(graph, language, question, new Repair(first.query(), first.error())), _ -> {});
    }

    /** Những câu đã lưu có tên giống câu hỏi nhất, tính theo số từ trùng nhau. */
    private List<Example> examples(Graph graph, Language language, String question) {
        Set<String> wanted = WordTokenizer.of(question);
        record Scored(Example example, double score) {}
        return queries.examples(graph, language).stream()
                .map(example -> {
                    Set<String> words = WordTokenizer.of(example.name());
                    long same = words.stream().filter(wanted::contains).count();
                    return new Scored(
                            example, words.isEmpty() ? 0 : (double) same / (words.size() + wanted.size() - same));
                })
                .filter(scored -> scored.score() > 0)
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(EXAMPLES)
                .map(Scored::example)
                .toList();
    }

    /** Mô hình hay bọc câu trong dấu ``` và viết thêm lời dẫn, dù đã dặn đừng. */
    private static String clean(String text) {
        Matcher fenced = FENCED.matcher(text);
        return (fenced.find() ? fenced.group(1) : text)
                .strip()
                .replaceAll("(?<!;);++$", "")
                .strip();
    }

    private static String cut(String text) {
        String value = text == null ? "" : text;
        return value.length() <= LONGEST_QUERY ? value : value.substring(0, LONGEST_QUERY);
    }
}

package vn.graphplatform.ai.answer.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.forbidden;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import vn.graphplatform.ai.answer.domain.AnswerSource;
import vn.graphplatform.ai.answer.domain.GraphText;
import vn.graphplatform.ai.ask.application.QueryWriter;
import vn.graphplatform.ai.ask.application.QueryWriter.Written;
import vn.graphplatform.ai.ask.domain.SchemaText;
import vn.graphplatform.ai.document.application.DocumentSearch;
import vn.graphplatform.ai.document.application.DocumentSearch.Found;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Request;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.ai.gateway.integration.AiGateway.Turn;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.api.GraphQueries;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.shared.error.DomainException;

/**
 * Hỏi đáp dựa trên đồ thị (GraphRAG): tìm trước những gì liên quan tới câu hỏi rồi mới nhờ mô hình trả lời, để câu trả
 * lời dựa trên dữ liệu thật và chỉ ra được lấy từ đâu. Mọi thứ đều tìm bằng quyền của người hỏi.
 */
@Service
public class AnswerService {
    private static final int LONGEST = 4_000;
    private static final int TURNS = 6;
    private static final int PASSAGES = 6;

    /** Tìm ở đâu trước khi trả lời. */
    public enum Mode {
        /** Không tìm gì, mô hình trả lời bằng kiến thức chung. */
        NONE,
        DOCUMENTS,
        GRAPH,
        BOTH;

        private boolean graph() {
            return this == GRAPH || this == BOTH;
        }

        private boolean documents() {
            return this == DOCUMENTS || this == BOTH;
        }
    }

    /** Đúng một đỉnh mà người hỏi đang xem. Tên có thể trùng nên phải nói bằng ID. */
    public record About(String label, Object id) {}

    /**
     * Một câu hỏi đã kiểm tra xong, trả lời được.
     *
     * @param about hỏi về đúng đỉnh này; null là hỏi về cả đồ thị
     */
    public record Question(Graph graph, String text, Mode mode, List<Turn> earlier, About about) {}

    /** Mẫu cho mô hình điền khi đọc hiểu câu hỏi. */
    record Plan(String question, List<String> names) {}

    /** @param notes những chỗ tìm chưa được trọn vẹn, để người hỏi biết mà cân nhắc */
    private record Findings(List<AnswerSource> sources, List<String> notes) {
        private static final Findings NOTHING = new Findings(List.of(), List.of());

        private static Findings note(String note) {
            return new Findings(List.of(), List.of(note));
        }
    }

    /** Nhận từng phần ngay khi có, để người hỏi không phải chờ tới cuối. */
    public interface Listener {
        void on(String type, Map<String, ?> content);
    }

    private final AiGateway aiGateway;
    private final AiOptions options;
    private final SchemaCatalog schemas;
    private final QueryWriter writer;
    private final GraphQueries queries;
    private final GraphSearch graph;
    private final DocumentSearch documentSearch;
    private final DocumentService documents;

    AnswerService(
            AiGateway aiGateway,
            AiOptions options,
            SchemaCatalog schemas,
            QueryWriter writer,
            GraphQueries queries,
            GraphSearch graph,
            DocumentSearch documentSearch,
            DocumentService documents) {
        this.aiGateway = aiGateway;
        this.options = options;
        this.schemas = schemas;
        this.writer = writer;
        this.queries = queries;
        this.graph = graph;
        this.documentSearch = documentSearch;
        this.documents = documents;
    }

    /** @param earlier những lượt hỏi đáp trước đó, chỉ vài lượt cuối được dùng */
    public Question question(Graph graph, String text, Mode mode, List<Turn> earlier, About about) {
        check(text != null && !text.isBlank(), "Chưa có câu hỏi");
        check(text.length() <= LONGEST, "Câu hỏi dài tối đa %d ký tự", LONGEST);
        List<Turn> turns = (earlier == null ? List.<Turn>of() : earlier)
                .stream()
                        .filter(turn -> turn.question() != null
                                && !turn.question().isBlank()
                                && turn.answer() != null
                                && !turn.answer().isBlank())
                        .map(turn -> new Turn(cut(turn.question()), cut(turn.answer())))
                        .toList();
        Question question = new Question(
                graph,
                text.strip(),
                mode == null ? Mode.BOTH : mode,
                turns.subList(Math.max(0, turns.size() - TURNS), turns.size()),
                about);
        aiGateway.check(ModelPurpose.CHAT, sends(question));
        if (question.mode() == Mode.DOCUMENTS && !documents.readable(graph)) {
            throw forbidden("Tài liệu chỉ dành cho người xem được cả đồ thị");
        }
        return question;
    }

    /** Câu trả lời trước đó có thể chứa dữ liệu, nên cũng phải được phép mới gửi lại. */
    private static Sends sends(Question question) {
        return question.mode() == Mode.NONE && question.earlier().isEmpty() ? Sends.SCHEMA : Sends.DATA;
    }

    /** Trả về cả câu trả lời; từng phần của nó đã được đưa cho {@code listener} trước đó. */
    public String answer(Question question, Listener listener) {
        Consumer<String> onText = text -> listener.on("delta", Map.of("text", text));
        if (question.mode() == Mode.NONE) {
            listener.on("step", Map.of("name", "answer"));
            return aiGateway.write(
                    new Request(
                            ModelPurpose.CHAT,
                            sends(question),
                            AiOptions.text("free"),
                            question.earlier(),
                            question.text()),
                    onText);
        }
        // Câu đứng một mình đã đủ ý để đem đi tìm. Câu hỏi tiếp phải nhờ mô hình đọc lại phần trò chuyện trước để biết
        // "anh ấy" là ai.
        boolean alone = question.about() != null || question.earlier().isEmpty();
        if (!alone) {
            listener.on("step", Map.of("name", "read"));
        }
        Plan plan = alone ? null : plan(question);
        listener.on("step", Map.of("name", "search"));
        Findings findings = question.about() != null ? about(question) : search(question, plan);
        List<AnswerSource> sources = AnswerSource.fit(findings.sources(), aiGateway.room(ModelPurpose.CHAT));
        List<Map<String, Object>> shown = new ArrayList<>();
        StringBuilder text = new StringBuilder("# Nguồn\n\n");
        for (int i = 1; i <= sources.size(); i++) {
            shown.add(sources.get(i - 1).show(i));
            text.append(sources.get(i - 1).write(i)).append("\n\n");
        }
        if (sources.isEmpty()) {
            text.append("(không tìm thấy gì liên quan)\n\n");
        }
        listener.on("sources", Map.of("sources", shown, "notes", findings.notes()));
        listener.on("step", Map.of("name", "answer"));
        text.append("# Câu hỏi\n\n").append(question.text());
        return aiGateway.write(
                new Request(
                        ModelPurpose.CHAT,
                        Sends.DATA,
                        options.prompt(Prompt.ANSWER),
                        question.earlier(),
                        text.toString()),
                onText);
    }

    private Plan plan(Question question) {
        String instructions = options.prompt(Prompt.PLAN) + "\n\n# Schema của đồ thị\n\n"
                + SchemaText.write(schemas.seen(question.graph()));
        Plan plan = aiGateway.fill(
                new Request(ModelPurpose.CHAT, Sends.DATA, instructions, question.earlier(), question.text()),
                Plan.class);
        return new Plan(
                plan.question() == null || plan.question().isBlank() ? question.text() : cut(plan.question()),
                plan.names() == null ? List.of() : plan.names());
    }

    /**
     * Đã biết hỏi về đỉnh nào thì không cần nhờ mô hình đọc hiểu câu hỏi hay viết câu truy vấn: nhanh hơn nhiều, và
     * không nhầm sang đỉnh trùng tên.
     */
    private Findings about(Question question) {
        GraphSearch.Part part = graph.around(
                question.graph(), question.about().label(), question.about().id());
        String name = part.names().getFirst();
        List<AnswerSource> sources = new ArrayList<>(List.of(new AnswerSource(
                AnswerSource.Kind.GRAPH,
                "Phần đồ thị quanh " + name,
                "Người dùng đang hỏi về: " + name + "\n" + part.text(),
                "Người dùng đang hỏi về: " + name + "\n" + part.brief(),
                Map.of("graph_view", part.picture().get("graph_view")))));
        if (!question.mode().documents() || !documents.readable(question.graph())) {
            return new Findings(sources, List.of());
        }
        Findings read = byDocuments(question.graph(), name + ". " + question.text());
        sources.addAll(read.sources());
        return new Findings(sources, read.notes());
    }

    /**
     * Ba nơi tìm cùng một lúc. Nơi nào không tìm được thì ghi lại vì sao, không làm hỏng cả câu trả lời.
     *
     * @param plan null nếu câu hỏi đứng một mình. Khi đó chỉ cần biết câu nhắc tới tên nào, và việc ấy chạy cùng lúc
     *     với việc viết câu truy vấn. Tên nào cũng đã thấy trong đồ thị thì khỏi phải gọi mô hình
     */
    private Findings search(Question question, Plan plan) {
        List<Callable<Findings>> places = new ArrayList<>();
        String asked = plan == null ? question.text() : plan.question();
        if (question.mode().graph()) {
            places.add(() -> byQuery(question.graph(), asked));
            places.add(() -> byNames(question.graph(), namesToFind(question, plan), question.text()));
        }
        if (question.mode().documents()) {
            places.add(() -> byDocuments(question.graph(), asked));
        }
        List<AnswerSource> sources = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Findings> place : places.stream()
                    .map(work -> pool.submit(CurrentUser.carry(work)))
                    .toList()) {
                Findings findings = place.get();
                sources.addAll(findings.sources());
                notes.addAll(findings.notes());
            }
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException known ? known : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng khi đang tìm", e);
        }
        return new Findings(sources, notes);
    }

    /** Tên nào trong câu hỏi cũng đã thấy trong đồ thị thì không cần mô hình chỉ thêm tên. */
    private List<String> namesToFind(Question question, Plan plan) {
        if (plan != null) {
            return plan.names();
        }
        if (graph.knows(question.graph(), question.text())) {
            return List.of();
        }
        return plan(question).names();
    }

    /** Câu hỏi cần đếm, lọc hay xếp hạng thì chỉ câu truy vấn mới trả lời đúng được. */
    private Findings byQuery(Graph graph, String question) {
        try {
            Written written = writer.write(graph, Language.CYPHER, question);
            if (!written.valid()) {
                return written.query().isEmpty()
                        ? Findings.NOTHING
                        : Findings.note("AI chưa viết được câu truy vấn đúng cho câu này, nên câu trả lời có thể "
                                + "thiếu. Hãy thử hỏi theo cách khác. Chi tiết: "
                                + written.error());
            }
            Map<String, Object> result = queries.read(graph, new Query(Language.CYPHER, written.query(), null));
            Schema schema = schemas.seen(graph);
            Map<?, ?> table = (Map<?, ?>) result.get("table_view");
            boolean truncated = Boolean.TRUE.equals(result.get("result_truncated"));
            return new Findings(
                    List.of(new AnswerSource(
                            AnswerSource.Kind.QUERY,
                            "Kết quả câu truy vấn",
                            describe(written.query(), table, truncated, GraphText.full(schema)),
                            describe(written.query(), table, truncated, GraphText.brief(schema)),
                            Map.of("query", written.query(), "table", table, "graph_view", result.get("graph_view")))),
                    List.of());
        } catch (DomainException e) {
            return Findings.note("Không hỏi được đồ thị bằng câu truy vấn: " + e.getMessage());
        }
    }

    /**
     * Kể lại kết quả câu truy vấn cho mô hình đọc. Mô hình nhỏ hay coi một dòng kết quả đứng riêng là không liên quan,
     * nên phải nói rõ nó từ đâu ra.
     */
    private static String describe(String query, Map<?, ?> table, boolean truncated, GraphText words) {
        // Không ra dòng nào có khi vì câu viết ngược chiều quan hệ, chưa phải là dữ liệu không có.
        if (table.get("rows") instanceof Collection<?> rows && rows.isEmpty()) {
            return "Câu truy vấn máy tự viết không ra dòng nào: " + query
                    + "\nCâu đó có thể viết chưa đúng, nên hãy tìm câu trả lời ở các nguồn khác trước.";
        }
        String more = truncated ? "\n(còn nữa nhưng máy chủ chỉ trả về ngần này dòng)" : "";
        return "Câu truy vấn này được viết riêng để tìm câu trả lời: " + query + "\nTìm được:\n" + words.table(table)
                + more;
    }

    private Findings byNames(Graph graph, List<String> names, String question) {
        try {
            GraphSearch.Part part = this.graph.around(graph, names, question);
            List<String> notes = part.complete()
                    ? List.of()
                    : List.of("Đồ thị lớn nên mới dò được một phần. Tạo chỉ mục SEARCH cho thuộc tính chứa "
                            + "tên thì sẽ tìm đủ và nhanh hơn");
            if (part.starts().isEmpty()) {
                return new Findings(List.of(), notes);
            }
            return new Findings(
                    List.of(new AnswerSource(
                            AnswerSource.Kind.GRAPH,
                            "Phần đồ thị quanh " + String.join(", ", part.names()),
                            part.text(),
                            part.brief(),
                            Map.of("graph_view", part.picture().get("graph_view")))),
                    notes);
        } catch (DomainException e) {
            return Findings.note("Không tìm được theo tên trong đồ thị: " + e.getMessage());
        }
    }

    private Findings byDocuments(Graph graph, String question) {
        if (!documents.readable(graph)) {
            return Findings.note("Bạn không xem được cả đồ thị nên không tìm trong tài liệu");
        }
        DocumentSearch.Result result = documentSearch.search(graph, question, PASSAGES);
        if (result.found().isEmpty()) {
            return Findings.NOTHING;
        }
        return new Findings(
                result.found().stream().map(AnswerService::source).toList(),
                result.wordsOnly() == null
                        ? List.of()
                        : List.of("Tài liệu chỉ được tìm theo từ: " + result.wordsOnly()));
    }

    private static AnswerSource source(Found found) {
        return new AnswerSource(
                AnswerSource.Kind.DOCUMENT,
                found.document() + ", đoạn " + found.seq(),
                found.content(),
                found.content(),
                Map.of(
                        "document_id",
                        found.documentId(),
                        "document",
                        found.document(),
                        "seq",
                        found.seq(),
                        "content",
                        found.content()));
    }

    private static String cut(String text) {
        return text.length() <= LONGEST ? text : text.substring(0, LONGEST) + "…";
    }
}

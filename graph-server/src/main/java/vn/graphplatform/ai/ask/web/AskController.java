package vn.graphplatform.ai.ask.web;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.graphplatform.ai.ask.application.QueryWriter;
import vn.graphplatform.ai.ask.application.QueryWriter.Prepared;
import vn.graphplatform.ai.ask.application.QueryWriter.Repair;
import vn.graphplatform.ai.ask.application.QueryWriter.Written;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;
import vn.graphplatform.web.api.EventStream;

/** Hỏi bằng lời, nhận về câu Cypher hoặc Gremlin. Ở đây chỉ viết câu; chạy hay không là do người dùng. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/text2gql")
class AskController {
    private static final Duration LIMIT = Duration.ofMinutes(10);

    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final QueryWriter writer;
    private final AiGateway aiGateway;

    AskController(GraphCatalog graphs, PermissionService permissions, QueryWriter writer, AiGateway aiGateway) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.writer = writer;
        this.aiGateway = aiGateway;
    }

    record Form(String question, String language, Repair repair) {
        Language parsed() {
            return switch (language == null ? "" : language.toLowerCase(Locale.ROOT)) {
                case "cypher" -> Language.CYPHER;
                case "", "gremlin" -> Language.GREMLIN;
                default -> throw bad("Không có ngôn ngữ truy vấn '%s'", language);
            };
        }
    }

    /** Giao diện hỏi ở đây để biết có cho hỏi bằng lời hay không. */
    @Allow.GraphReader
    @GetMapping("/config")
    Object config(@PathVariable String space, @PathVariable String graph) {
        boolean allowed = permissions.runs(space, graph);
        Optional<String> model =
                allowed && aiGateway.obstacle(ModelPurpose.QUERY, Sends.SCHEMA).isEmpty()
                        ? aiGateway.name(ModelPurpose.QUERY)
                        : Optional.empty();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("available", model.isPresent());
        // Không cho từng người nhập khóa riêng: khóa dịch vụ chỉ do quản trị viên giữ.
        view.put("custom_available", false);
        view.put("model", model.orElse(null));
        view.put("reason", model.isPresent() ? null : reasonUnavailable(allowed));
        return view;
    }

    private static String reasonUnavailable(boolean allowed) {
        return allowed ? "not_configured" : "authentication_required";
    }

    @Audit("Nhờ AI viết câu truy vấn")
    @Allow.GraphRunner
    @PostMapping
    Object write(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        long start = System.nanoTime();
        Graph target = graphs.get(space, graph);
        Language language = form.parsed();
        Prepared prepared = writer.prepare(target, language, form.question(), form.repair());
        Written written = writer.write(target, language, prepared, _ -> {});
        return view(written, Duration.ofNanos(System.nanoTime() - start).toMillis());
    }

    /** Như trên, nhưng gửi dần câu truy vấn ngay khi mô hình đang viết. */
    @Audit("Nhờ AI viết câu truy vấn")
    @Allow.GraphRunner
    @PostMapping("/stream")
    ResponseEntity<SseEmitter> stream(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        Graph target = graphs.get(space, graph);
        Language language = form.parsed();
        // Soạn ở đây chứ không ở luồng riêng, để câu hỏi trống hay chưa bật mô hình được báo bằng mã lỗi HTTP như
        // thường.
        Prepared prepared = writer.prepare(target, language, form.question(), form.repair());
        aiGateway.check(ModelPurpose.QUERY, Sends.SCHEMA);
        return EventStream.open(LIMIT, out -> CurrentUser.carry(() -> sendQuery(out, target, language, prepared)));
    }

    /** Chạy ở luồng riêng của lần gửi dần, dưới tên người đã hỏi. */
    private Written sendQuery(EventStream out, Graph target, Language language, Prepared prepared) {
        out.send("waiting", Map.of());
        Written written = writer.write(target, language, prepared, text -> out.send("delta", Map.of("text", text)));
        out.send("result", view(written, out.elapsed()));
        return written;
    }

    private static Map<String, Object> view(Written written, long duration) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("query", written.query());
        view.put("valid", written.valid());
        view.put("language", written.language().task());
        view.put("error", written.error());
        view.put("duration_ms", duration);
        return view;
    }
}

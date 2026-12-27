package vn.graphplatform.ai.answer.web;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.graphplatform.ai.answer.application.AnswerService;
import vn.graphplatform.ai.answer.application.AnswerService.About;
import vn.graphplatform.ai.answer.application.AnswerService.Mode;
import vn.graphplatform.ai.answer.application.AnswerService.Question;
import vn.graphplatform.ai.gateway.integration.AiGateway.Turn;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;
import vn.graphplatform.web.api.EventStream;

/**
 * Hỏi đáp dựa trên đồ thị và tài liệu. Máy chủ không giữ cuộc trò chuyện: bên hỏi gửi lại những lượt trước nếu muốn hỏi
 * tiếp.
 */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/answers")
class AnswerController {
    private static final Duration LIMIT = Duration.ofMinutes(10);

    private final GraphCatalog graphs;
    private final AnswerService answers;

    AnswerController(GraphCatalog graphs, AnswerService answers) {
        this.graphs = graphs;
        this.answers = answers;
    }

    record Form(String question, Mode mode, List<Turn> history, About about) {}

    @Audit("Hỏi đáp bằng AI")
    @Allow.GraphRunner
    @PostMapping
    Object answer(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        long start = System.nanoTime();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("answer", answers.answer(question(space, graph, form), (type, content) -> {
            if (type.equals("sources")) {
                view.putAll(content);
            }
        }));
        view.put("duration_ms", Duration.ofNanos(System.nanoTime() - start).toMillis());
        return view;
    }

    /** Như trên, nhưng gửi dần: đang làm bước nào, tìm được nguồn nào, rồi câu trả lời hiện ra từng chữ. */
    @Audit("Hỏi đáp bằng AI")
    @Allow.GraphRunner
    @PostMapping("/stream")
    ResponseEntity<SseEmitter> stream(@PathVariable String space, @PathVariable String graph, @RequestBody Form form) {
        Question question = question(space, graph, form);
        return EventStream.open(LIMIT, out -> CurrentUser.carry(() -> sendAnswer(out, question)));
    }

    /** Chạy ở luồng riêng của lần gửi dần, dưới tên người đã hỏi. */
    private String sendAnswer(EventStream out, Question question) {
        String answer = answers.answer(question, out::send);
        out.send("result", Map.of("answer", answer, "duration_ms", out.elapsed()));
        return answer;
    }

    private Question question(String space, String graph, Form form) {
        return answers.question(graphs.get(space, graph), form.question(), form.mode(), form.history(), form.about());
    }
}

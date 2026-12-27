package vn.graphplatform.ai;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ai.gateway.application.ModelSettings.Form;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.shared.text.WordTokenizer;

/** Dịch vụ mô hình giả, chạy ngay trong kiểm thử: ghi lại mọi yêu cầu nhận được và trả lời theo kịch bản. */
public final class FakeModel implements AutoCloseable {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int DIMENSIONS = 64;

    /** Một yêu cầu đã nhận. */
    public record Received(String path, String key, JsonNode body) {
        /** Toàn bộ những gì đã gửi, viết liền thành chữ. */
        public String text() {
            StringBuilder all = new StringBuilder(body.path("system").asString(""));
            body.path("system").forEach(part -> all.append(part.path("text").asString("")));
            for (JsonNode message : body.path("messages")) {
                JsonNode content = message.path("content");
                all.append('\n').append(content.isString() ? content.asString() : "");
                content.forEach(part -> all.append(part.path("text").asString("")));
            }
            return all.toString();
        }

        /** Dịch vụ có được yêu cầu viết đúng mẫu JSON không. */
        public boolean structured() {
            return body.has("response_format") || body.path("output_config").has("format");
        }
    }

    /** @param status khác 200 là báo lỗi, {@code text} là câu báo lỗi */
    public record Reply(int status, String text, String finish) {
        public static Reply text(String text) {
            return new Reply(200, text, "stop");
        }

        public static Reply error(int status, String message) {
            return new Reply(status, message, null);
        }
    }

    public final List<Received> received = new CopyOnWriteArrayList<>();
    private final HttpServer server;
    private volatile Function<Received, Reply> script = _ -> Reply.text("OK");

    public FakeModel() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", exchange -> {
            try (exchange) {
                answer(exchange);
            }
        });
        server.start();
    }

    public String address() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public Form form(Provider provider, boolean enabled, boolean shareData) {
        return new Form(
                provider,
                provider == Provider.ANTHROPIC ? address() : address() + "/v1",
                "mô-hình-thử",
                "khoa-bi-mat-123",
                enabled,
                shareData);
    }

    /** Từ giờ trả lời thế này. Những yêu cầu đã nhận trước đó bị quên đi. */
    public void answers(Function<Received, Reply> script) {
        this.script = script;
        received.clear();
    }

    public void answers(String text) {
        answers(_ -> Reply.text(text));
    }

    public Received last() {
        return received.getLast();
    }

    private void answer(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String bearer = exchange.getRequestHeaders().getFirst("Authorization");
        Received request = new Received(
                path,
                bearer != null
                        ? bearer.replace("Bearer ", "")
                        : exchange.getRequestHeaders().getFirst("X-Api-Key"),
                JSON.readTree(exchange.getRequestBody().readAllBytes()));
        received.add(request);
        Reply reply =
                path.endsWith("/embeddings") && script.apply(request).status() == 200 ? null : script.apply(request);
        if (reply == null) {
            send(exchange, 200, "application/json", vectors(request.body()));
        } else if (reply.status() != 200) {
            send(
                    exchange,
                    reply.status(),
                    "application/json",
                    JSON.writeValueAsString(
                            path.endsWith("/messages")
                                    ? Map.of(
                                            "type",
                                            "error",
                                            "error",
                                            Map.of("type", "invalid_request_error", "message", reply.text()))
                                    : Map.of("error", Map.of("message", reply.text(), "type", "x", "code", "x"))));
        } else {
            send(exchange, 200, "text/event-stream", path.endsWith("/messages") ? anthropic(reply) : openAi(reply));
        }
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String openAi(Reply reply) {
        StringBuilder events = new StringBuilder();
        for (String piece : pieces(reply.text())) {
            events.append(chunk(List.of(Map.of("index", 0, "delta", Map.of("role", "assistant", "content", piece)))));
        }
        events.append(chunk(List.of(Map.of("index", 0, "delta", Map.of(), "finish_reason", reply.finish()))));
        return events.append("data: [DONE]\n\n").toString();
    }

    private static String chunk(List<?> choices) {
        return "data: "
                + JSON.writeValueAsString(Map.of(
                        "id", "x", "object", "chat.completion.chunk", "created", 1, "model", "m", "choices", choices))
                + "\n\n";
    }

    private static String anthropic(Reply reply) {
        StringBuilder events = new StringBuilder();
        event(events, "message_start", """
                {"type": "message_start", "message": {"id": "msg_1", "type": "message", "role": "assistant", "model": "m", "content": [],
                 "stop_reason": null, "stop_sequence": null, "usage": {"input_tokens": 1, "output_tokens": 1}}}""");
        event(
                events,
                "content_block_start",
                "{\"type\": \"content_block_start\", \"index\": 0, \"content_block\": "
                        + "{\"type\": \"text\", \"text\": \"\"}}");
        for (String piece : pieces(reply.text())) {
            event(
                    events,
                    "content_block_delta",
                    JSON.writeValueAsString(Map.of(
                            "type",
                            "content_block_delta",
                            "index",
                            0,
                            "delta",
                            Map.of("type", "text_delta", "text", piece))));
        }
        event(events, "content_block_stop", "{\"type\": \"content_block_stop\", \"index\": 0}");
        event(
                events,
                "message_delta",
                "{\"type\": \"message_delta\", \"delta\": {\"stop_reason\": \""
                        + (reply.finish().equals("stop") ? "end_turn" : reply.finish())
                        + "\", \"stop_sequence\": null}, \"usage\": {\"output_tokens\": 5}}");
        event(events, "message_stop", "{\"type\": \"message_stop\"}");
        return events.toString();
    }

    private static void event(StringBuilder events, String name, String data) {
        events.append("event: ")
                .append(name)
                .append("\ndata: ")
                .append(data.replace("\n", ""))
                .append("\n\n");
    }

    private static List<String> pieces(String text) {
        List<String> pieces = new ArrayList<>();
        for (int i = 0; i < text.length(); i += 7) {
            pieces.add(text.substring(i, Math.min(text.length(), i + 7)));
        }
        return pieces;
    }

    /** Vector đếm từ: hai đoạn càng nhiều từ chung thì càng gần nhau, đủ để kiểm việc tìm theo nghĩa. */
    private static String vectors(JsonNode body) {
        List<Map<String, Object>> data = new ArrayList<>();
        for (JsonNode text : body.path("input")) {
            float[] vector = new float[DIMENSIONS];
            for (String word : WordTokenizer.of(text.asString())) {
                vector[Math.floorMod(word.hashCode(), DIMENSIONS)]++;
            }
            data.add(Map.of("object", "embedding", "index", data.size(), "embedding", vector));
        }
        return JSON.writeValueAsString(Map.of(
                "object",
                "list",
                "model",
                "m",
                "data",
                data.reversed(),
                "usage",
                Map.of("prompt_tokens", 1, "total_tokens", 1)));
    }

    @Override
    public void close() {
        server.stop(0);
    }
}

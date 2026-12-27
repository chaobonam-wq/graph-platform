package vn.graphplatform.support;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Một người gọi API qua mạng thật, đăng nhập bằng mật khẩu như trên trình duyệt hoặc dùng API token như một chương
 * trình.
 */
public final class Visitor {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http =
            HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    private final String address;
    private final String token;

    private Visitor(int port, String token) {
        this.address = "http://127.0.0.1:" + port + "/api/v1.3";
        this.token = token;
    }

    public static Visitor nobody(int port) {
        return new Visitor(port, null);
    }

    public static Visitor withToken(int port, String token) {
        return new Visitor(port, token);
    }

    /** Tài khoản do {@link People} tạo. */
    public static Visitor signIn(int port, String username) throws Exception {
        Visitor visitor = new Visitor(port, null);
        HttpResponse<String> answer =
                visitor.post("/auth/login", Map.of("user_name", username, "user_password", "mat-khau-thu"));
        if (answer.statusCode() != 200) {
            throw new AssertionError(answer.body());
        }
        return visitor;
    }

    /** Tạo một API token cho chính mình. */
    public JsonNode newToken() throws Exception {
        return JSON.readTree(post("/auth/tokens", Map.of("name", "Kiểm thử")).body())
                .path("data");
    }

    public HttpResponse<String> post(String path, Object body) throws IOException, InterruptedException {
        return send(request(path)
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(JSON.writeValueAsString(body))));
    }

    public HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path));
    }

    public HttpResponse<String> delete(String path) throws IOException, InterruptedException {
        return send(request(path).DELETE());
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(address + path))
                .header("Accept", "application/json, text/event-stream");
        return token == null ? request : request.header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return http.send(request.build(), BodyHandlers.ofString());
    }
}

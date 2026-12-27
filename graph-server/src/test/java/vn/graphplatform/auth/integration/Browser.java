package vn.graphplatform.auth.integration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Một trình duyệt: giữ cookie, và không gửi cookie SameSite=Strict khi được trang khác đưa tới. */
public final class Browser {
    private record Cookie(String value, boolean strict) {}

    private final HttpClient http = HttpClient.newHttpClient();
    private final String home;
    private final Map<String, Cookie> cookies = new LinkedHashMap<>();

    Browser(int port) {
        home = "http://127.0.0.1:" + port;
    }

    HttpResponse<String> send(String method, String path, String body, boolean fromElsewhere) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(path.startsWith("http") ? path : home + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        String sent = cookies.entrySet().stream()
                .filter(cookie -> !fromElsewhere || !cookie.getValue().strict)
                .map(cookie -> cookie.getKey() + "=" + cookie.getValue().value)
                .collect(Collectors.joining("; "));
        if (!sent.isEmpty()) {
            request.header("Cookie", sent);
        }
        HttpResponse<String> answer = http.send(request.build(), BodyHandlers.ofString());
        for (String set : answer.headers().allValues("Set-Cookie")) {
            String[] pair = set.split(";", 2)[0].split("=", 2);
            cookies.put(pair[0], new Cookie(pair[1], set.contains("SameSite=Strict")));
        }
        return answer;
    }

    HttpResponse<String> get(String path) throws Exception {
        return send("GET", path, null, false);
    }

    static String location(HttpResponse<String> answer) {
        return answer.headers()
                .firstValue("Location")
                .orElseThrow(() -> new AssertionError(answer.statusCode() + " " + answer.body()));
    }

    /**
     * Bấm nút đăng nhập, sang máy chủ danh tính rồi quay về. Trả về địa chỉ của câu trả lời cuối cùng mà máy chủ đồ thị
     * đưa tới.
     */
    String company(boolean link) throws Exception {
        return location(send("GET", leave(link), null, true));
    }

    /** Như {@link #company} nhưng dừng lại ngay trước khi quay về. */
    String leave(boolean link) throws Exception {
        String there = location(get(CompanyLogin.ROOT + "/start/company" + (link ? "?link=true" : "")));
        HttpResponse<String> answer =
                http.send(HttpRequest.newBuilder(URI.create(there)).build(), BodyHandlers.ofString());
        return location(answer);
    }
}

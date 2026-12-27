package vn.graphplatform.cluster.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Version;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.raft.LeaderChanged;
import vn.graphplatform.cluster.raft.RaftNode;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.store.error.NotLeadingException;
import vn.graphplatform.web.api.RequestId;

/**
 * Gửi nguyên một yêu cầu sang máy chính rồi đưa câu trả lời về, từng đoạn một nên file lớn hay câu trả lời gửi dần đều
 * qua được.
 */
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class Forwarder implements AutoCloseable {
    /** Địa chỉ mạng của người gọi thật. */
    static final String CLIENT = "X-Graph-Client";
    /** Có trong câu trả lời nghĩa là máy đó không phải máy chính, và chưa làm gì với yêu cầu. */
    static final String NOT_LEADER = "X-Graph-Not-Leader";
    /** Những dòng chỉ nói về một chặng đường truyền, và những dòng thư viện tự viết. */
    private static final Set<String> OWN = Set.of(
            "connection",
            "content-length",
            "expect",
            "host",
            "keep-alive",
            "te",
            "trailer",
            "transfer-encoding",
            "upgrade",
            "http2-settings",
            CLIENT.toLowerCase(Locale.ROOT),
            RequestId.HEADER.toLowerCase(Locale.ROOT),
            RaftNode.SECRET_HEADER.toLowerCase(Locale.ROOT));

    private static final String PLAIN = "-._~!$&'()*+,;=:@/?%";

    private final HttpClient client = HttpClient.newBuilder()
            .version(Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final String secret;
    /** Luồng nào đang chờ máy nào. */
    private final Map<Thread, String> waiting = new HashMap<>();

    Forwarder(ClusterSettings settings) {
        this.secret = settings.secret();
    }

    /** Máy chính cũ hỏng hẳn thì không bao giờ trả lời, nên ai đang chờ nó thì thôi. */
    @EventListener
    void onLeaderChanged(LeaderChanged event) {
        synchronized (waiting) {
            waiting.forEach((thread, address) -> {
                if (!address.equals(event.address())) {
                    thread.interrupt();
                }
            });
        }
    }

    /** @return false nếu chưa có gì được gửi đi hay trả về, nên thử máy khác được */
    boolean forward(
            String address, HttpServletRequest request, ForwardedBody forwardedBody, HttpServletResponse response)
            throws IOException {
        if (!forwardedBody.canSend()) {
            throw new NotLeadingException(
                    "Máy chính vừa đổi giữa lúc đang nhận một yêu cầu lớn. Yêu cầu này chưa được làm, hãy gửi lại",
                    null);
        }
        synchronized (waiting) {
            waiting.put(Thread.currentThread(), address);
        }
        try {
            HttpResponse<InputStream> answer =
                    client.send(copy(address, request, forwardedBody), BodyHandlers.ofInputStream());
            try (InputStream content = answer.body()) {
                if (answer.headers().firstValue(NOT_LEADER).isPresent()) {
                    return false;
                }
                give(answer, content, response);
            }
            return true;
        } catch (IOException | InterruptedException e) {
            boolean unsent = e instanceof ConnectException || e instanceof HttpConnectTimeoutException;
            if (!response.isCommitted() && (unsent || HttpMethod.GET.matches(request.getMethod()))) {
                return false;
            }
            throw new NotLeadingException(
                    "Máy chính vừa dừng giữa lúc đang làm, không biết việc này đã "
                            + "xong hay chưa. Hãy xem lại rồi thử lại",
                    e);
        } finally {
            synchronized (waiting) {
                waiting.remove(Thread.currentThread());
                // Bị gọi dậy đúng lúc vừa xong thì cái dấu đó không được theo luồng này sang việc khác.
                Thread.interrupted();
            }
        }
    }

    private HttpRequest copy(String address, HttpServletRequest request, ForwardedBody forwardedBody) {
        String query = request.getQueryString();
        String target = request.getRequestURI() + (query == null ? "" : "?" + query);
        HttpRequest.Builder copy = HttpRequest.newBuilder(URI.create("http://" + address + encoded(target)))
                .method(request.getMethod(), forwardedBody.publisher());
        for (String name : Collections.list(request.getHeaderNames())) {
            if (OWN.contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Collections.list(request.getHeaders(name)).forEach(value -> copy.header(name, value));
        }
        // Hai máy cùng ghi một mã, nên lần theo được yêu cầu qua cả hai nhật ký.
        return copy.header(CLIENT, request.getRemoteAddr())
                .header(RequestId.HEADER, RequestId.of(LogTrace.current()))
                .header(RaftNode.SECRET_HEADER, secret)
                .build();
    }

    /** Tomcat nhận vài ký tự chưa mã hóa mà {@link URI} không nhận. */
    private static String encoded(String target) {
        StringBuilder out = new StringBuilder();
        target.codePoints().forEach(c -> {
            if (c < 128 && (Character.isLetterOrDigit(c) || PLAIN.indexOf(c) >= 0)) {
                out.appendCodePoint(c);
            } else {
                for (byte b : Character.toString(c).getBytes(StandardCharsets.UTF_8)) {
                    out.append('%').append(String.format("%02X", b));
                }
            }
        });
        return out.toString();
    }

    private static void give(HttpResponse<InputStream> answer, InputStream body, HttpServletResponse response)
            throws IOException {
        response.setStatus(answer.statusCode());
        answer.headers().map().forEach((name, values) -> {
            if (!OWN.contains(name.toLowerCase(Locale.ROOT))) {
                values.forEach(value -> response.addHeader(name, value));
            }
        });
        answer.headers().firstValueAsLong("content-length").ifPresent(response::setContentLengthLong);
        OutputStream out = response.getOutputStream();
        byte[] buffer = new byte[1 << 14];
        for (int read = body.read(buffer); read >= 0; read = body.read(buffer)) {
            out.write(buffer, 0, read);
            // Hết phần đang có sẵn thì đẩy đi luôn, vì câu trả lời của AI tới từng chữ.
            if (body.available() == 0) {
                out.flush();
            }
        }
        response.flushBuffer();
    }

    @Override
    public void close() {
        client.shutdownNow();
    }
}

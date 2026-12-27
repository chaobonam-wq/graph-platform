package vn.graphplatform.cluster.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.raft.LeaderChanged;
import vn.graphplatform.cluster.raft.RaftNode;
import vn.graphplatform.store.error.NotLeadingException;

/** Máy chính ở đây là một máy chủ HTTP nhỏ, trả lời theo ý từng bài. */
@Timeout(30)
class ForwarderTest {
    private static final String SECRET = "0123456789abcdef";

    private final Forwarder forwarder = new Forwarder(new ClusterSettings(
            true, "a", List.of("a=h"), Path.of("raft"), SECRET, DataSize.ofMegabytes(1), Duration.ofSeconds(1)));
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private HttpServer leader;
    private String address;

    @BeforeEach
    void open() throws IOException {
        leader = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        leader.setExecutor(threads);
        leader.start();
        address = "127.0.0.1:" + leader.getAddress().getPort();
    }

    @AfterEach
    void close() {
        forwarder.close();
        leader.stop(0);
        threads.shutdownNow();
    }

    private void answer(HttpHandler handler) {
        leader.createContext("/", handler);
    }

    private static MockHttpServletRequest request(String method, String path, byte[] content) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        if (content != null) {
            request.setContent(content);
        }
        request.setRemoteAddr("10.9.8.7");
        return request;
    }

    private boolean forward(MockHttpServletRequest request) throws IOException {
        return forwarder.forward(address, request, ForwardedBody.of(request), response);
    }

    private static void reply(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    @Test
    @DisplayName("OPS-5: yêu cầu sang máy chính nguyên vẹn: địa chỉ có chữ lạ, tham số, "
            + "header và nội dung; câu trả lời về cũng vậy")
    void unchanged() throws Exception {
        CompletableFuture<List<String>> seen = new CompletableFuture<>();
        answer(exchange -> {
            var headers = exchange.getRequestHeaders();
            seen.complete(List.of(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().toString(),
                    headers.get("X-Two").toString(),
                    headers.getFirst(Forwarder.CLIENT),
                    headers.getFirst(RaftNode.SECRET_HEADER),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            exchange.getResponseHeaders().add("Set-Cookie", "x=1");
            exchange.getResponseHeaders().add("Set-Cookie", "y=2");
            reply(exchange, 409, "trùng".getBytes(StandardCharsets.UTF_8));
        });
        MockHttpServletRequest request =
                request("PUT", "/graphs/a%22b/v/[1]", "nội dung".getBytes(StandardCharsets.UTF_8));
        request.setQueryString("q={\"a\":1}&r=%20");
        request.addHeader("X-Two", "1");
        request.addHeader("X-Two", "2");
        // Người ngoài tự khai địa chỉ và mật khẩu thì không được mang theo.
        request.addHeader(Forwarder.CLIENT, "1.1.1.1");
        request.addHeader(RaftNode.SECRET_HEADER, "đoán bừa");

        assertThat(forward(request)).isTrue();
        assertThat(seen.get())
                .containsExactly(
                        "PUT",
                        "/graphs/a%22b/v/%5B1%5D?q=%7B%22a%22:1%7D&r=%20",
                        "[1, 2]",
                        "10.9.8.7",
                        SECRET,
                        "nội dung");
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getHeaders("Set-Cookie")).containsExactly("x=1", "y=2");
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo("trùng");
    }

    @Test
    @DisplayName("OPS-5: máy kia nói nó không phải máy chính thì thử lại được, nội dung vẫn còn nguyên")
    void notLeader() throws Exception {
        answer(exchange -> {
            boolean second = exchange.getRequestURI().getQuery() != null;
            if (!second) {
                exchange.getResponseHeaders().add(Forwarder.NOT_LEADER, "true");
            }
            reply(exchange, 200, exchange.getRequestBody().readAllBytes());
        });
        MockHttpServletRequest request = request("POST", "/a", "abc".getBytes(StandardCharsets.UTF_8));
        ForwardedBody forwardedBody = ForwardedBody.of(request);
        assertThat(forwarder.forward(address, request, forwardedBody, response)).isFalse();
        assertThat(response.isCommitted()).isFalse();
        request.setQueryString("lan=2");
        assertThat(forwarder.forward(address, request, forwardedBody, response)).isTrue();
        assertThat(response.getContentAsString()).isEqualTo("abc");
    }

    @Test
    @DisplayName("OPS-5: yêu cầu lớn được gửi dần chứ không giữ hết trong bộ nhớ, nên chỉ gửi được một lần; "
            + "không gửi lại được thì nói rõ là chưa làm")
    void largeBody() throws Exception {
        byte[] large = new byte[5 << 20];
        Arrays.fill(large, (byte) 7);
        answer(exchange -> {
            byte[] got = exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().add(Forwarder.NOT_LEADER, "true");
            reply(exchange, Arrays.equals(got, large) ? 200 : 500, new byte[0]);
        });
        MockHttpServletRequest request = request("POST", "/a", large);
        ForwardedBody forwardedBody = ForwardedBody.of(request);
        assertThat(forwarder.forward(address, request, forwardedBody, response)).isFalse();
        assertThatThrownBy(() -> forwarder.forward(address, request, forwardedBody, response))
                .isInstanceOf(NotLeadingException.class)
                .hasMessageContaining("chưa được làm");
    }

    @Test
    @DisplayName("OPS-5: chưa nối được thì thử lại được; đứt giữa chừng thì chỉ thử lại việc đọc, việc ghi phải "
            + "báo là không biết đã xong chưa")
    void broken() throws Exception {
        answer(HttpExchange::close);
        assertThat(forward(request("GET", "/a", null))).isFalse();
        assertThatThrownBy(() -> forward(request("POST", "/a", new byte[3])))
                .isInstanceOf(NotLeadingException.class)
                .hasMessageContaining("không biết");
        leader.stop(0);
        assertThat(forward(request("POST", "/a", new byte[3]))).isFalse();
    }

    @Test
    @DisplayName("OPS-5: câu trả lời gửi dần thì tới người dùng từng đoạn một, không đợi đủ")
    void streaming() throws Exception {
        CountDownLatch firstSeen = new CountDownLatch(1);
        answer(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write("một".getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
            try {
                exchange.getResponseBody()
                        .write(
                                firstSeen.await(10, TimeUnit.SECONDS)
                                        ? "+hai".getBytes(StandardCharsets.UTF_8)
                                        : new byte[0]);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            exchange.close();
        });
        CompletableFuture<Boolean> done = CompletableFuture.supplyAsync(
                () -> {
                    try {
                        return forward(request("POST", "/a", null));
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                },
                threads);
        while (!response.getContentAsString(StandardCharsets.UTF_8).equals("một")) {
            Thread.sleep(5);
        }
        firstSeen.countDown();
        assertThat(done.get()).isTrue();
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo("một+hai");
    }

    @Test
    @DisplayName("OPS-5: máy chính treo cứng thì ai đang chờ nó được gọi dậy ngay khi có máy chính mới")
    void hanging() throws Exception {
        CountDownLatch arrived = new CountDownLatch(1);
        answer(exchange -> {
            arrived.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                exchange.close();
            }
        });
        CompletableFuture<Boolean> waiting = CompletableFuture.supplyAsync(
                () -> {
                    try {
                        return forward(request("POST", "/a", null));
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                },
                threads);
        arrived.await();
        forwarder.onLeaderChanged(new LeaderChanged(address));
        Thread.sleep(200);
        assertThat(waiting).isNotDone();
        forwarder.onLeaderChanged(new LeaderChanged("127.0.0.1:1"));
        assertThatThrownBy(waiting::get)
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(NotLeadingException.class);
    }
}

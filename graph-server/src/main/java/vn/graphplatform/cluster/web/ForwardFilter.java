package vn.graphplatform.cluster.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.raft.RaftNode;
import vn.graphplatform.store.error.NotLeadingException;
import vn.graphplatform.web.api.Envelope;

/**
 * Đứng trước cả đăng nhập, chỉ sau chỗ đặt mã cho yêu cầu. Gọi vào máy nào cũng được: không phải máy chính thì yêu cầu
 * được chuyển nguyên vẹn sang máy chính, và đang đổi máy chính thì yêu cầu chờ một lúc. Hai thứ mỗi máy tự trả lời:
 * {@code /actuator}, để theo dõi từng máy, và dữ liệu cho máy khác tới chép.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class ForwardFilter extends OncePerRequestFilter {
    private static final String COPY = RaftNode.COPY_PATH;
    private static final long WAIT = TimeUnit.SECONDS.toNanos(15);
    private static final long LOOK_MS = 50;

    private final RaftNode node;
    private final Forwarder forwarder;
    private final byte[] secret;
    private final JsonMapper json;

    ForwardFilter(RaftNode node, Forwarder forwarder, ClusterSettings settings, JsonMapper json) {
        this.node = node;
        this.forwarder = forwarder;
        this.secret = settings.secret().getBytes(StandardCharsets.UTF_8);
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.equals(COPY)) {
            sendCopy(request, response);
            return;
        }
        if (path.startsWith("/actuator")) {
            next.doFilter(request, response);
            return;
        }
        try {
            answer(request, response, next);
        } catch (NotLeadingException e) {
            refuse(response, HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), path);
        }
    }

    private void answer(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        if (fromServer(request)) {
            // Không chuyển tiếp nữa kẻo hai máy đẩy qua đẩy lại. Máy gửi tới sẽ tự tìm máy chính khác.
            if (!answerHere(new Forwarded(request), response, next)) {
                response.setHeader(Forwarder.NOT_LEADER, "true");
            }
            return;
        }
        ForwardedBody forwardedBody = null;
        long end = System.nanoTime() + WAIT;
        while (System.nanoTime() < end) {
            if (forwardedBody == null && answerHere(request, response, next)) {
                return;
            }
            String leader = node.leaderAddress();
            // Nội dung đã đọc ra rồi thì có vừa thành máy chính cũng phải gửi cho chính mình qua mạng.
            if (leader != null && (forwardedBody != null || !leader.equals(node.ownAddress()))) {
                if (forwardedBody == null) {
                    forwardedBody = ForwardedBody.of(request);
                }
                if (forwarder.forward(leader, request, forwardedBody, response)) {
                    return;
                }
            }
            pause();
        }
        refuse(
                response,
                HttpStatus.SERVICE_UNAVAILABLE,
                "Các máy chủ đang bầu máy chính hoặc không đủ quá nửa số máy đang chạy, hãy thử lại sau ít phút",
                request.getRequestURI());
    }

    /** @return false nếu máy này không phải máy chính, và chưa làm gì */
    private boolean answerHere(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        if (!leading() || !node.enter()) {
            return false;
        }
        try {
            next.doFilter(request, response);
            return true;
        } finally {
            node.leave();
        }
    }

    /** Hỏi lại các máy kia mỗi lần, vì máy chính cũ có thể chưa biết mình đã bị thay. */
    private boolean leading() {
        if (!node.leading()) {
            return false;
        }
        try {
            node.confirm();
            return true;
        } catch (NotLeadingException e) {
            return false;
        }
    }

    private boolean fromServer(HttpServletRequest request) {
        String given = request.getHeader(RaftNode.SECRET_HEADER);
        return given != null && MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), secret);
    }

    private void sendCopy(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!fromServer(request)) {
            refuse(response, HttpStatus.FORBIDDEN, "Địa chỉ này chỉ dành cho các máy chủ trong cụm", COPY);
        } else if (!node.complete()) {
            refuse(response, HttpStatus.SERVICE_UNAVAILABLE, "Máy này cũng chưa có đủ dữ liệu", COPY);
        } else {
            response.setContentType("application/zip");
            node.send(response.getOutputStream());
        }
    }

    private void refuse(HttpServletResponse response, HttpStatus status, String message, String path)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status.value());
        if (status == HttpStatus.SERVICE_UNAVAILABLE) {
            response.setHeader(HttpHeaders.RETRY_AFTER, "5");
        }
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(Envelope.error(status, message, path)));
    }

    private static void pause() {
        try {
            Thread.sleep(LOOK_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Với nhật ký và danh sách địa chỉ được phép thì người gọi là người gọi thật, không phải máy chủ vừa chuyển yêu cầu
     * tới.
     */
    private static final class Forwarded extends HttpServletRequestWrapper {
        private final String address;

        Forwarded(HttpServletRequest request) {
            super(request);
            this.address = request.getHeader(Forwarder.CLIENT);
        }

        @Override
        public String getRemoteAddr() {
            return address == null ? super.getRemoteAddr() : address;
        }

        @Override
        public String getRemoteHost() {
            return getRemoteAddr();
        }
    }
}

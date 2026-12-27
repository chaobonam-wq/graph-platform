package vn.graphplatform.cluster.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.unit.DataSize;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.raft.RaftNode;
import vn.graphplatform.store.error.NotLeadingException;

class ForwardFilterTest {
    private static final String SECRET = "0123456789abcdef";

    private final RaftNode node = mock();
    private final Forwarder forwarder = mock();
    private final ForwardFilter filter = new ForwardFilter(
            node,
            forwarder,
            new ClusterSettings(
                    true, "a", List.of("a=h"), Path.of("raft"), SECRET, DataSize.ofMegabytes(1), Duration.ofSeconds(1)),
            JsonMapper.builder().build());
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1.3/x");
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain next = new MockFilterChain();

    private void leading(boolean leading) {
        when(node.leading()).thenReturn(leading);
        when(node.enter()).thenReturn(leading);
        when(node.ownAddress()).thenReturn("a:1");
        when(node.leaderAddress()).thenReturn(leading ? "a:1" : "b:1");
    }

    @Test
    @DisplayName("OPS-5: máy chính tự trả lời; chỉ tin địa chỉ người gọi khi máy gửi tới biết mật khẩu của cụm")
    void leaderAnswers() throws Exception {
        leading(true);
        request.setRemoteAddr("10.0.0.2");
        request.addHeader(Forwarder.CLIENT, "10.9.8.7");
        filter.doFilter(request, response, next);
        assertThat(next.getRequest().getRemoteAddr()).isEqualTo("10.0.0.2");

        MockHttpServletRequest trusted = new MockHttpServletRequest("POST", "/api/v1.3/x");
        trusted.addHeader(Forwarder.CLIENT, "10.9.8.7");
        trusted.addHeader(RaftNode.SECRET_HEADER, SECRET);
        MockFilterChain then = new MockFilterChain();
        filter.doFilter(trusted, new MockHttpServletResponse(), then);
        assertThat(then.getRequest().getRemoteAddr()).isEqualTo("10.9.8.7");
    }

    @Test
    @DisplayName("OPS-5: máy phụ chuyển yêu cầu đi; nhận phải yêu cầu do máy khác chuyển "
            + "tới thì trả lại ngay chứ không đẩy tiếp")
    void followerForwards() throws Exception {
        leading(false);
        when(forwarder.forward(eq("b:1"), any(), any(), any())).thenReturn(false, true);
        filter.doFilter(request, response, next);
        assertThat(next.getRequest()).isNull();

        MockHttpServletRequest forwarded = new MockHttpServletRequest("POST", "/api/v1.3/y");
        forwarded.addHeader(RaftNode.SECRET_HEADER, SECRET);
        MockHttpServletResponse returned = new MockHttpServletResponse();
        filter.doFilter(forwarded, returned, next);
        assertThat(returned.getHeader(Forwarder.NOT_LEADER)).isNotNull();
        assertThat(next.getRequest()).isNull();
    }

    @Test
    @DisplayName("OPS-5: máy chính cũ chưa biết mình bị thay thì hỏi lại sẽ biết, và không trả lời bằng dữ liệu cũ")
    void oldLeader() throws Exception {
        leading(true);
        doThrow(new NotLeadingException()).when(node).confirm();
        when(node.leaderAddress()).thenReturn("b:1");
        when(forwarder.forward(eq("b:1"), any(), any(), any())).thenReturn(true);
        filter.doFilter(request, response, next);
        assertThat(next.getRequest()).isNull();
    }

    @Test
    @DisplayName("OPS-5: không biết việc đã xong hay chưa thì báo 503 kèm lý do")
    void unknownResult() throws Exception {
        leading(false);
        when(forwarder.forward(any(), any(), any(), any()))
                .thenThrow(new NotLeadingException("không biết đã xong chưa", null));
        filter.doFilter(request, response, next);
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("không biết đã xong chưa");
    }

    @Test
    @DisplayName("OPS-5: trọn bộ dữ liệu chỉ gửi cho máy biết mật khẩu của cụm; theo dõi thì máy nào tự trả lời máy đó")
    void ownAddresses() throws Exception {
        leading(false);
        when(node.complete()).thenReturn(true);
        MockHttpServletRequest copy = new MockHttpServletRequest("GET", RaftNode.COPY_PATH);
        copy.addHeader(RaftNode.SECRET_HEADER, "sai");
        filter.doFilter(copy, response, next);
        assertThat(response.getStatus()).isEqualTo(403);
        verify(node, never()).send(any());

        filter.doFilter(new MockHttpServletRequest("GET", "/actuator/health"), new MockHttpServletResponse(), next);
        assertThat(next.getRequest()).isNotNull();
    }
}

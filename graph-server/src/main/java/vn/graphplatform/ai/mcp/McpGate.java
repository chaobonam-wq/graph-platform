package vn.graphplatform.ai.mcp;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.web.api.Envelope;

/**
 * Cửa MCP đóng cho tới khi quản trị viên mở, vì qua đây dữ liệu đi thẳng tới trợ lý AI mà người dùng tự chọn. Lớp này
 * đứng sau phần đăng nhập, nên người chưa có API token bị chặn từ trước đó.
 */
@Component
class McpGate extends OncePerRequestFilter {
    private final AiOptions options;
    private final JsonMapper json;
    private final String path;

    McpGate(
            AiOptions options,
            JsonMapper json,
            @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String path) {
        this.options = options;
        this.json = json;
        this.path = path;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        if (options.mcp()) {
            next.doFilter(request, response);
            return;
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter()
                .write(json.writeValueAsString(Envelope.error(
                        HttpStatus.FORBIDDEN, "Quản trị viên chưa mở cửa cho trợ lý AI bên ngoài", path)));
    }
}

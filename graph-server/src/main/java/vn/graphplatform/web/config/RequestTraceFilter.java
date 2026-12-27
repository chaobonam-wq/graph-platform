package vn.graphplatform.web.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.web.api.RequestId;

/**
 * Đứng ngoài cùng: đặt mã cho từng yêu cầu. Muốn thấy mọi yêu cầu trong nhật ký thì bật
 * {@code logging.level.vn.graphplatform.web.config.RequestTraceFilter=debug}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestTraceFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestTraceFilter.class);

    /** Câu trả lời gửi dần thì khi xong, yêu cầu đi qua đây lần nữa, trên một luồng khác. */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain next)
            throws ServletException, IOException {
        String given =
                isAsyncDispatch(request) ? response.getHeader(RequestId.HEADER) : request.getHeader(RequestId.HEADER);
        String id = RequestId.of(given);
        response.setHeader(RequestId.HEADER, id);
        long start = System.nanoTime();
        try (LogTrace.Scope _ = LogTrace.start(id)) {
            next.doFilter(request, response);
            log(request, response, start);
        }
    }

    /** Chỉ ghi mẫu của địa chỉ, vì ID của đỉnh nằm ngay trên địa chỉ mà nội dung đồ thị thì không được vào nhật ký. */
    private static void log(HttpServletRequest request, HttpServletResponse response, long start) {
        Object address = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (LOG.isDebugEnabled() && address != null) {
            LOG.debug(
                    "{} {} → {}, {} ms",
                    request.getMethod(),
                    address,
                    response.getStatus(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }
}

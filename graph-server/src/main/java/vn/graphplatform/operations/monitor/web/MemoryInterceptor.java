package vn.graphplatform.operations.monitor.web;

import static vn.graphplatform.shared.error.DomainException.busy;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.graphplatform.operations.monitor.application.MemoryGuard;

/** Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. */
@Component
public class MemoryInterceptor implements HandlerInterceptor {
    private final MemoryGuard memory;

    MemoryInterceptor(MemoryGuard memory) {
        this.memory = memory;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Lượt ASYNC là phần kết của một yêu cầu đã nhận từ trước, phải để nó trả lời cho xong.
        boolean finishing = request.getDispatcherType() == DispatcherType.ASYNC;
        if (!finishing && memory.isFull()) {
            throw busy("Máy chủ sắp hết bộ nhớ nên tạm không nhận việc mới, hãy thử lại sau ít phút");
        }
        return true;
    }
}

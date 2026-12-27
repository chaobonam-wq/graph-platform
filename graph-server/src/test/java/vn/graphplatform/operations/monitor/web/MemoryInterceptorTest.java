package vn.graphplatform.operations.monitor.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.graphplatform.operations.monitor.application.MemoryGuard;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;

class MemoryInterceptorTest {
    private final MemoryGuard memory = mock(MemoryGuard.class);
    private final MemoryInterceptor interceptor = new MemoryInterceptor(memory);

    private boolean accepts(DispatcherType type) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(type);
        return interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
    }

    @Test
    @DisplayName("OPS-4: còn bộ nhớ thì nhận việc mới")
    void acceptsWhenThereIsRoom() {
        assertThat(accepts(DispatcherType.REQUEST)).isTrue();
    }

    @Test
    @DisplayName("OPS-4: hết bộ nhớ thì từ chối việc mới, còn việc đang chạy vẫn được chạy nốt")
    void refusesNewWorkOnly() {
        when(memory.isFull()).thenReturn(true);
        assertThatThrownBy(() -> accepts(DispatcherType.REQUEST))
                .isInstanceOfSatisfying(
                        DomainException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.BUSY));
        assertThat(accepts(DispatcherType.ASYNC)).isTrue();
    }
}

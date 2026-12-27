package vn.graphplatform.operations.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.graphplatform.operations.audit.web.AuditInterceptor;
import vn.graphplatform.operations.monitor.web.MemoryInterceptor;

/** Những việc làm quanh mọi yêu cầu gửi tới API. */
@Configuration
class WebInterceptorConfig implements WebMvcConfigurer {
    private final AuditInterceptor audit;
    private final MemoryInterceptor memory;

    WebInterceptorConfig(AuditInterceptor audit, MemoryInterceptor memory) {
        this.audit = audit;
        this.memory = memory;
    }

    /** Nhật ký đứng ngoài cùng, nên yêu cầu bị từ chối vì thiếu bộ nhớ cũng được ghi lại. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(audit).addPathPatterns("/api/**");
        registry.addInterceptor(memory)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/*/config", "/api/*/auth/**", "/api/*/operations/**");
    }
}

package vn.graphplatform.web.config;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Envelope;

/**
 * Bọc kết quả của mọi địa chỉ dưới {@link ApiPaths#ROOT} vào {@link Envelope}, để controller chỉ cần trả về dữ liệu.
 */
@RestControllerAdvice("vn.graphplatform")
class EnvelopeAdvice implements ResponseBodyAdvice<Object> {
    @Override
    public boolean supports(MethodParameter method, Class<? extends HttpMessageConverter<?>> converter) {
        // Chữ thuần, như file schema tải về, thì giữ nguyên.
        return !StringHttpMessageConverter.class.isAssignableFrom(converter);
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter method,
            MediaType type,
            Class<? extends HttpMessageConverter<?>> converter,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        return body instanceof Envelope || !request.getURI().getRawPath().startsWith(ApiPaths.ROOT)
                ? body
                : Envelope.ok(body);
    }
}

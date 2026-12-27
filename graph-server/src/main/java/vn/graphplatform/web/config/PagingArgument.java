package vn.graphplatform.web.config;

import static vn.graphplatform.shared.error.DomainException.bad;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import vn.graphplatform.shared.paging.Paging;

/**
 * Đọc {@code ?page_no=&page_size=} thành {@link Paging}, để {@code Paging} không phải biết tham số trên địa chỉ tên là
 * gì.
 */
final class PagingArgument implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Paging.class;
    }

    @Override
    public Paging resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        return new Paging(number(request, "page_no"), number(request, "page_size"));
    }

    private static Integer number(NativeWebRequest request, String name) {
        String text = request.getParameter(name);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.strip());
        } catch (NumberFormatException e) {
            throw bad("Tham số %s phải là số nguyên", name);
        }
    }
}

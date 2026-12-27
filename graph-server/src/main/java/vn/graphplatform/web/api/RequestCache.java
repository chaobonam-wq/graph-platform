package vn.graphplatform.web.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Những gì yêu cầu đang xử lý đã hỏi rồi thì không hỏi lại (mẫu Identity Map). Liệt kê 100 đồ thị là 100 lần xét quyền
 * của cùng một người, mà quyền đó chỉ cần đọc từ SQL một lần. Yêu cầu sau lại hỏi mới, nên đổi quyền vẫn có tác dụng
 * ngay.
 *
 * <p>Việc chạy ngoài một yêu cầu, như tác vụ nền, thì lần nào cũng hỏi thẳng.
 */
public final class RequestCache {
    private static final String NAME = RequestCache.class.getName();

    private RequestCache() {}

    /** Gọi một lần ở đầu mỗi yêu cầu. */
    public static void start(HttpServletRequest request) {
        request.setAttribute(NAME, new ConcurrentHashMap<String, Object>());
    }

    @SuppressWarnings("unchecked")
    public static <T> T get(String question, Supplier<T> ask) {
        Map<String, Object> known = known();
        if (known == null) {
            return ask.get();
        }
        Object answer = known.get(question);
        if (answer == null) {
            answer = ask.get();
            known.put(question, answer);
        }
        return (T) answer;
    }

    /** Đã biết câu trả lời nhờ việc khác. */
    public static void put(String question, Object answer) {
        Map<String, Object> known = known();
        if (known != null) {
            known.put(question, answer);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> known() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        return request == null
                ? null
                : (Map<String, Object>) request.getAttribute(NAME, RequestAttributes.SCOPE_REQUEST);
    }
}

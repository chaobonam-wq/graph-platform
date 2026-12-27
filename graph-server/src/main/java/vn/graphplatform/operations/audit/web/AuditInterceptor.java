package vn.graphplatform.operations.audit.web;

import static vn.graphplatform.operations.audit.application.AuditLog.cut;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.operations.audit.application.AuditLog;
import vn.graphplatform.operations.audit.domain.AuditEntry;
import vn.graphplatform.web.api.Audit;
import vn.graphplatform.web.api.AuditTarget;

/** Ghi nhật ký cho mọi địa chỉ API có nhãn {@link Audit}, kể cả khi việc đó bị từ chối. */
@Component
public class AuditInterceptor implements HandlerInterceptor {
    private static final String START = "audit.start";

    private final AuditLog log;

    AuditInterceptor(AuditLog log) {
        this.log = log;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Câu trả lời gửi dần thì hàm này được gọi hai lần, lần sau là lúc đã xong.
        if (request.getAttribute(START) == null) {
            request.setAttribute(START, System.nanoTime());
        }
        return true;
    }

    private static String describeAction(Audit.Done done, Audit audit) {
        if (done != null) {
            return done.what();
        }
        return audit == null ? "" : audit.value();
    }

    /** @param names những phần còn lại của đường dẫn, dùng khi controller không nói rõ việc này tác động vào đâu */
    private static String describeTarget(Object target, Map<String, String> names) {
        if (target != null) {
            return target.toString();
        }
        return names.isEmpty() ? null : String.join(", ", names.values());
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request, HttpServletResponse response, Object handler, Exception error) {
        Audit audit = handler instanceof HandlerMethod method ? method.getMethodAnnotation(Audit.class) : null;
        Audit.Done done = (Audit.Done) request.getAttribute(Audit.DONE);
        String what = describeAction(done, audit);
        if (what.isEmpty()) {
            return;
        }
        Map<String, String> names = new TreeMap<>();
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> known) {
            known.forEach((name, value) -> names.put(name.toString(), value.toString()));
        }
        String space = done != null ? done.space() : names.remove("space");
        String graph = done != null ? done.graph() : names.remove("graph");
        Object who = request.getAttribute(Audit.WHO);
        String about = describeTarget(request.getAttribute(AuditTarget.NAME), names);
        AuditEntry entry = new AuditEntry(
                null,
                LocalDateTime.now(),
                cut(who == null ? CurrentUser.name() : who.toString(), 64),
                request.getRemoteAddr(),
                what,
                cut(space, 48),
                cut(graph, 48),
                cut(about, 200),
                done != null ? done.status() : response.getStatus(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - (long) request.getAttribute(START)));
        if (audit != null && audit.often()) {
            log.addSoon(entry);
        } else {
            log.add(entry);
        }
    }
}

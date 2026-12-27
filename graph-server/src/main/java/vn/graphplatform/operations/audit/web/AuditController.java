package vn.graphplatform.operations.audit.web;

import java.text.Collator;
import java.time.LocalDate;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.operations.audit.application.AuditLog;
import vn.graphplatform.operations.audit.domain.AuditFilter;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Xem nhật ký. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations/audit")
class AuditController {
    private final AuditLog log;
    private final RequestMappingHandlerMapping addresses;

    AuditController(AuditLog log, @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping addresses) {
        this.log = log;
        this.addresses = addresses;
    }

    /** Tên mọi việc có thể có trong nhật ký, để chọn khi lọc. */
    @Allow.SuperAdmin
    @GetMapping("/actions")
    Object actions() {
        return addresses.getHandlerMethods().values().stream()
                .map(method -> method.getMethodAnnotation(Audit.class))
                .filter(audit -> audit != null && !audit.value().isEmpty())
                .map(Audit::value)
                .distinct()
                .sorted(Collator.getInstance(Locale.of("vi")))
                .toList();
    }

    @Allow.SuperAdmin
    @GetMapping
    Object page(
            @RequestParam(defaultValue = "") String username,
            @RequestParam(defaultValue = "") String action,
            @RequestParam(defaultValue = "") String space,
            @RequestParam(defaultValue = "") String graph,
            @RequestParam(defaultValue = "false") boolean failed,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            Paging paging) {
        return log.page(new AuditFilter(username, action, space, graph, failed, from, to), paging);
    }
}

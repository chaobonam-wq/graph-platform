package vn.graphplatform.operations.audit.persistence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import vn.graphplatform.operations.audit.domain.AuditFilter;

/**
 * {@link AuditFilter} đã đổi thành những giá trị mà câu SQL dùng được.
 *
 * @param spaces tên kỹ thuật của những không gian khớp với chữ trong {@code space}
 * @param graphs tên kỹ thuật của những đồ thị khớp với chữ trong {@code graph}
 * @param status mã HTTP nhỏ nhất cần lấy: 0 là mọi việc, 400 là chỉ những việc không được
 * @param stop chỉ lấy những việc xảy ra trước lúc này
 */
public record AuditCriteria(
        String username,
        String action,
        String space,
        List<String> spaces,
        String graph,
        List<String> graphs,
        int status,
        LocalDateTime start,
        LocalDateTime stop) {
    private static final LocalDate LONG_AGO = LocalDate.of(2000, 1, 1);
    private static final LocalDate FAR_AWAY = LocalDate.of(9999, 1, 1);

    public static AuditCriteria of(AuditFilter filter, List<String> spaces, List<String> graphs) {
        LocalDate first = filter.from() == null ? LONG_AGO : filter.from();
        LocalDate dayAfterLast = filter.to() == null ? FAR_AWAY : filter.to().plusDays(1);
        return new AuditCriteria(
                filter.username().strip(),
                filter.action(),
                filter.space().strip(),
                spaces,
                filter.graph().strip(),
                graphs,
                filter.failed() ? 400 : 0,
                first.atStartOfDay(),
                dayAfterLast.atStartOfDay());
    }
}

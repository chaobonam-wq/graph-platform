package vn.graphplatform.operations.audit.domain;

import java.time.LocalDate;

/**
 * Điều kiện mà người xem nhật ký chọn. Để trống điều kiện nào thì bỏ qua điều kiện đó. Người, không gian và đồ thị thì
 * chỉ cần gõ một phần tên.
 *
 * @param failed true là chỉ những việc không được
 * @param to ngày cuối, tính cả ngày đó
 */
public record AuditFilter(
        String username, String action, String space, String graph, boolean failed, LocalDate from, LocalDate to) {}

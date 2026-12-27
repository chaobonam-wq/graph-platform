package vn.graphplatform.web.api;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Tên của thứ mà yêu cầu đang làm tác động tới, để cột "Đối tượng" của nhật ký ghi "Nhân viên y tế" chứ không ghi số 7.
 *
 * <p>Gọi trước khi làm: việc bị từ chối cũng phải biết là định đụng vào cái gì, còn xóa xong thì không tra lại được tên
 * nữa.
 */
public final class AuditTarget {
    /** Tên thuộc tính của yêu cầu. Không có thì nhật ký dùng những gì nằm trong địa chỉ. */
    public static final String NAME = "audit.target";

    private AuditTarget() {}

    /** @param name trống thì thôi */
    public static void about(String name) {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request != null && name != null && !name.isBlank()) {
            request.setAttribute(NAME, name.strip(), RequestAttributes.SCOPE_REQUEST);
        }
    }
}

package vn.graphplatform.auth.domain;

import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;

/** Người này có thật nhưng chưa vào được. */
public final class LoginRefusedException extends DomainException {
    /** Vì sao chưa vào được, kèm câu nói cho người dùng. */
    public enum Reason {
        NO_ACCOUNT("Bạn chưa có tài khoản ở đây, hãy nhờ quản trị hệ thống mở"),
        NAME_TAKEN("Tên của bạn trùng với một tài khoản đã có. Nếu đó là của bạn thì đăng nhập bằng mật khẩu "
                + "rồi nối hai tài khoản với nhau"),
        BAD_NAME("Máy chủ danh tính không cho biết tên nào dùng làm tên đăng nhập được"),
        DISABLED("Tài khoản này đang bị khóa, hãy hỏi quản trị hệ thống"),
        USED("Tài khoản công ty này đã nối với một tài khoản khác"),
        ALREADY_LINKED("Tài khoản của bạn đã nối với một tài khoản công ty, hãy bỏ nối trước");

        private final String message;

        Reason(String message) {
            this.message = message;
        }
    }

    public final Reason reason;

    public LoginRefusedException(Reason reason) {
        super(ErrorCode.ACCESS_DENIED, reason.message);
        this.reason = reason;
    }
}

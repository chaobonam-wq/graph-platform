package vn.graphplatform.shared.error;

/** Yêu cầu không làm được. Câu báo lỗi được trả nguyên cho người dùng, nên phải viết để họ đọc hiểu. */
public class DomainException extends RuntimeException implements CodedError {
    private final ErrorCode code;

    protected DomainException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public static DomainException bad(String message, Object... args) {
        return new DomainException(ErrorCode.INVALID_ARGUMENT, message.formatted(args));
    }

    public static DomainException missing(String message, Object... args) {
        return new DomainException(ErrorCode.NOT_FOUND, message.formatted(args));
    }

    public static DomainException conflict(String message, Object... args) {
        return new DomainException(ErrorCode.CONFLICT, message.formatted(args));
    }

    /** Chưa biết người gọi là ai. */
    public static DomainException unauthorized(String message) {
        return new DomainException(ErrorCode.UNAUTHENTICATED, message);
    }

    public static DomainException forbidden(String message, Object... args) {
        return new DomainException(ErrorCode.ACCESS_DENIED, message.formatted(args));
    }

    public static DomainException busy(String message) {
        return new DomainException(ErrorCode.BUSY, message);
    }

    /** Một máy chủ khác mà mình cần đang không trả lời. Lát nữa thử lại thì có thể được. */
    public static DomainException unreachable(String message, Object... args) {
        return new DomainException(ErrorCode.UPSTREAM_FAILED, message.formatted(args));
    }

    /** Báo yêu cầu sai nếu {@code ok} là false. */
    public static void check(boolean ok, String message, Object... args) {
        if (!ok) {
            throw bad(message, args);
        }
    }

    /** Cùng lỗi này, thêm chữ ở đầu câu để biết lỗi xảy ra ở đâu. */
    public DomainException at(String place) {
        return new DomainException(code, place + ": " + getMessage());
    }

    @Override
    public ErrorCode code() {
        return code;
    }
}

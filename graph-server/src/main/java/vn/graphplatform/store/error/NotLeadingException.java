package vn.graphplatform.store.error;

import vn.graphplatform.shared.error.CodedError;
import vn.graphplatform.shared.error.ErrorCode;

/** Máy chủ này không còn là máy chính, nên không được ghi nữa. */
public final class NotLeadingException extends StoreException implements CodedError {
    public NotLeadingException(String message, Throwable cause) {
        super(message, cause);
    }

    public NotLeadingException() {
        this("Hệ thống đang chuyển sang máy chủ khác, hãy thử lại sau vài giây", null);
    }

    @Override
    public ErrorCode code() {
        return ErrorCode.UNAVAILABLE;
    }
}

package vn.graphplatform.store.error;

import vn.graphplatform.shared.error.CodedError;
import vn.graphplatform.shared.error.ErrorCode;

/** Kho đã đóng: đồ thị vừa bị xóa, vừa được thay kho mới, hoặc cả máy chủ đang tắt. */
public final class StoreClosedException extends StoreException implements CodedError {
    private final ErrorCode code;

    public StoreClosedException() {
        this("Đồ thị vừa bị xóa hoặc vừa được thay dữ liệu, hãy thử lại", ErrorCode.CONFLICT);
    }

    private StoreClosedException(String message, ErrorCode code) {
        super(message, null);
        this.code = code;
    }

    public static StoreClosedException stopping() {
        return new StoreClosedException("Máy chủ đang tắt, hãy thử lại sau ít phút", ErrorCode.UNAVAILABLE);
    }

    @Override
    public ErrorCode code() {
        return code;
    }
}

package vn.graphplatform.store.error;

import vn.graphplatform.shared.error.CodedError;
import vn.graphplatform.shared.error.ErrorCode;

/** Hai giao dịch cùng muốn sửa một chỗ. Làm lại từ đầu thì thường sẽ được. */
public final class ConflictException extends StoreException implements CodedError {
    public ConflictException(Throwable cause) {
        super("Có yêu cầu khác đang sửa cùng dữ liệu, hãy thử lại", cause);
    }

    @Override
    public ErrorCode code() {
        return ErrorCode.CONFLICT;
    }
}

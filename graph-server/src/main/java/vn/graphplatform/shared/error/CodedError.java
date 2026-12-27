package vn.graphplatform.shared.error;

/**
 * Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc. Ngoại lệ khác bị coi là lỗi của máy chủ.
 */
public interface CodedError {
    ErrorCode code();

    String getMessage();
}

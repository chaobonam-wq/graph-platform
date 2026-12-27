package vn.graphplatform.shared.error;

/** Lỗi thuộc loại nào. Chia theo việc người gọi nên làm gì tiếp, còn lỗi cụ thể ra sao thì đọc câu báo lỗi. */
public enum ErrorCode {
    /** Yêu cầu sai, sửa lại rồi mới gửi tiếp được. */
    INVALID_ARGUMENT,
    /** Chưa biết người gọi là ai. */
    UNAUTHENTICATED,
    ACCESS_DENIED,
    NOT_FOUND,
    /** Đụng với dữ liệu đang có, hoặc với người khác đang sửa cùng chỗ. */
    CONFLICT,
    /** Đang có quá nhiều việc, lát nữa thử lại. */
    BUSY,
    /** Một máy chủ khác mà mình cần đang không trả lời. */
    UPSTREAM_FAILED,
    /** Máy chủ này tạm thời chưa phục vụ được, ví dụ đang đổi máy chính. */
    UNAVAILABLE
}

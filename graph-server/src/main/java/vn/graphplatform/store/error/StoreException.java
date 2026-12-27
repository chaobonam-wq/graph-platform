package vn.graphplatform.store.error;

/** Lỗi khi đọc hoặc ghi xuống đĩa. */
public class StoreException extends RuntimeException {
    public StoreException(String message, Throwable cause) {
        super(message, cause);
    }
}

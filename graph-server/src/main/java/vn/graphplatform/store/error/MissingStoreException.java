package vn.graphplatform.store.error;

/** Nhật ký nói tới một kho mà máy này không có, nghĩa là máy này thiếu dữ liệu và phải chép lại từ máy khác. */
public final class MissingStoreException extends StoreException {
    public MissingStoreException(String store) {
        super("Máy chủ này thiếu kho " + store, null);
    }
}

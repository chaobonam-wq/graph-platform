package vn.graphplatform.graphdata.model;

/** Làm gì khi thêm một đỉnh hoặc cạnh đã có sẵn. */
public enum IfExists {
    /** Thay toàn bộ thuộc tính. */
    REPLACE,
    /** Giữ nguyên cái đang có. */
    KEEP,
    /** Báo lỗi. */
    FAIL
}

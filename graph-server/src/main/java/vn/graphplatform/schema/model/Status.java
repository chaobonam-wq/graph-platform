package vn.graphplatform.schema.model;

/** Trạng thái của một loại hoặc một chỉ mục. */
public enum Status {
    /** Chỉ mục đang được dựng từ dữ liệu có sẵn. Lần ghi mới đã ghi vào chỉ mục, nhưng chưa dùng để tìm được. */
    CREATING,
    CREATED,
    /** Đã xóa, dữ liệu đang được dọn ở nền. */
    DELETING,
    /** Dựng không thành, cần dựng lại. */
    INVALID
}

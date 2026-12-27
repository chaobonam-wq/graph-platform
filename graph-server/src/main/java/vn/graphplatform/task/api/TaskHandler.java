package vn.graphplatform.task.api;

/** Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ. */
public interface TaskHandler {
    /** Tên loại, không trùng nhau. */
    String type();

    /**
     * Làm việc và trả về kết quả, null cũng được. Ứng dụng tắt giữa chừng thì việc được làm lại từ đầu, nên chạy lại
     * phải an toàn.
     */
    Object run(TaskRun run) throws Exception;

    /** Được gọi khi {@link #run} báo lỗi, để dọn dẹp. Không gọi khi tác vụ bị hủy hay ứng dụng đang tắt. */
    default void failed(TaskRun run) {}
}

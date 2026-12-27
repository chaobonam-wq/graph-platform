package vn.graphplatform.task.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một tác vụ nền.
 *
 * @param input dữ liệu vào, dạng JSON
 * @param result kết quả dạng JSON, hoặc câu báo lỗi nếu không thành
 * @param system tác vụ do hệ thống tự tạo để giữ dữ liệu đúng, người dùng không hủy được
 * @param attempts đã bắt đầu bao nhiêu lần mà chưa lần nào kết thúc, tức là số lần máy chủ sập giữa chừng
 */
@Table
public record Task(
        @Id Long id,
        long graphId,
        String type,
        String name,
        Status status,
        int progress,
        String input,
        String result,
        boolean system,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        int attempts) {
    /** Tác vụ đang ở đâu. */
    public enum Status {
        NEW,
        RUNNING,
        SUCCESS,
        FAILED,
        CANCELLED;

        public boolean finished() {
            return this != NEW && this != RUNNING;
        }
    }
}

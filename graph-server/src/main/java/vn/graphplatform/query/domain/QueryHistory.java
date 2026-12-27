package vn.graphplatform.query.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import vn.graphplatform.query.model.Language;

/**
 * Một lần chạy câu truy vấn.
 *
 * @param duration thời gian chạy, tính bằng mili giây
 * @param error câu báo lỗi, null nếu không có lỗi
 * @param reads đã đọc bao nhiêu đỉnh và cạnh, 0 nếu không đếm được
 * @param shape câu sau khi bỏ các giá trị cụ thể, xem {@link QueryShape}
 * @param taskId tác vụ đang chạy câu này, null nếu câu chạy ngay
 */
@Table
public record QueryHistory(
        @Id Long id,
        long graphId,
        String username,
        Language language,
        String content,
        Status status,
        long duration,
        long reads,
        String shape,
        String error,
        Long taskId,
        LocalDateTime createdAt) {
    /** Câu đã chạy tới đâu. */
    public enum Status {
        RUNNING,
        /** Chạy ở nền và đang mở giao dịch ghi. Máy chủ chết ở đúng lúc này thì không biết đã ghi hay chưa. */
        WRITING,
        SUCCESS,
        FAILED
    }
}

package vn.graphplatform.ingest.job.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một việc nhập: đọc nguồn nào, thành đỉnh và cạnh gì, khi nào chạy.
 *
 * @param mapping cột nào thành thuộc tính nào, dạng JSON
 * @param onlyNew mỗi lần chạy chỉ đọc phần mới thêm từ lần trước
 * @param enabled lịch đang bật; với LIVE là đang theo dõi nguồn
 * @param creator người lưu lần cuối, lịch chạy với quyền của họ
 */
@Table
public record ImportJob(
        @Id Long id,
        long graphId,
        String name,
        long datasourceId,
        String mapping,
        boolean onlyNew,
        Schedule schedule,
        String cron,
        boolean enabled,
        LocalDateTime nextAt,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
    /** Khi nào thì công việc tự chạy. */
    public enum Schedule {
        /** Chỉ chạy khi có người bấm. */
        MANUAL,
        CRON,
        /** Chạy suốt, có dữ liệu mới là nhập ngay. */
        LIVE
    }

    /** Đã tới giờ hẹn. */
    public boolean due(LocalDateTime now) {
        return enabled && nextAt != null && !nextAt.isAfter(now);
    }
}

package vn.graphplatform.ingest.job.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một lần chạy của một việc nhập.
 *
 * @param taskId tác vụ nền đang làm việc này, null nếu là việc chạy suốt
 * @param rowsFailed số dòng không nhập được
 * @param progress phần trăm, -1 là không biết
 * @param message vì sao dừng, hoặc đang gặp trục trặc gì
 */
@Table
public record ImportRun(
        @Id Long id,
        long jobId,
        Status status,
        Long taskId,
        long rowsRead,
        long rowsFailed,
        long vertices,
        long edges,
        int progress,
        String message,
        String creator,
        LocalDateTime startedAt,
        LocalDateTime updatedAt) {
    /** Lần chạy này đang ở đâu. */
    public enum Status {
        WAITING,
        RUNNING,
        SUCCESS,
        FAILED,
        STOPPED;

        public boolean finished() {
            return this != WAITING && this != RUNNING;
        }
    }
}

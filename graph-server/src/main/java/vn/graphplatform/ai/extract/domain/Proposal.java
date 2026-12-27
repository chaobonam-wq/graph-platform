package vn.graphplatform.ai.extract.domain;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một lần đề xuất đỉnh và cạnh, chờ người duyệt.
 *
 * @param documentId tài liệu được đọc, null nếu văn bản được đưa thẳng vào {@code content}
 * @param note lời dặn thêm của người gửi cho mô hình
 * @param total số đoạn phải đọc
 * @param done số đoạn đã đọc xong
 * @param message điều người duyệt cần biết, ví dụ vì sao dừng giữa chừng
 */
@Table
public record Proposal(
        @Id Long id,
        long graphId,
        String name,
        Long documentId,
        String content,
        String note,
        int total,
        int done,
        Status status,
        String message,
        Long taskId,
        String creator,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
    /** Lần đọc văn bản này đang tới đâu. */
    public enum Status {
        /** Mô hình còn đang đọc. Những mục đã có thì duyệt được rồi. */
        READING,
        READY,
        /** Chưa đọc hết thì bị dừng. Làm tiếp được từ chỗ đó. */
        STOPPED
    }

    public Proposal with(int done, Status status, String message) {
        return new Proposal(
                id,
                graphId,
                name,
                documentId,
                content,
                note,
                total,
                done,
                status,
                message,
                taskId,
                creator,
                createdAt,
                LocalDateTime.now());
    }

    public Proposal with(long taskId) {
        return new Proposal(
                id,
                graphId,
                name,
                documentId,
                content,
                note,
                total,
                done,
                status,
                message,
                taskId,
                creator,
                createdAt,
                LocalDateTime.now());
    }
}

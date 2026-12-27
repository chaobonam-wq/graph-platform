package vn.graphplatform.operations.backup.domain;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một bản sao lưu đã xong. Ghi tên đồ thị chứ không ghi số hiệu, vì đồ thị bị xóa rồi vẫn cần bản này để lấy lại.
 *
 * @param file tên file trong thư mục sao lưu
 * @param automatic do lịch tạo ra, nên cũng do lịch xóa đi
 */
@Table
public record Backup(
        @Id Long id,
        String space,
        String graph,
        String nickname,
        String file,
        long size,
        boolean automatic,
        String creator,
        LocalDateTime createdAt) {
    /** Viết ngày như trên giao diện. */
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Tên cho người đọc: của đồ thị nào, lúc nào. */
    public String title() {
        return nickname + ", bản lúc " + SHOWN.format(createdAt);
    }
}

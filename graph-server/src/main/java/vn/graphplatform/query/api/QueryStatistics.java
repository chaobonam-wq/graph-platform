package vn.graphplatform.query.api;

import java.time.LocalDateTime;
import java.util.List;
import vn.graphplatform.query.model.Language;

/** Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người. */
public interface QueryStatistics {
    /**
     * Những lần chạy có chung một dạng câu trên cùng một đồ thị. Mọi khoảng thời gian tính bằng mili giây.
     *
     * @param shape câu sau khi thay các giá trị cụ thể bằng dấu hỏi
     * @param sample nguyên văn của lần chạy lâu nhất, để mở ra xem lại
     * @param reads số đỉnh và cạnh đã đọc trong lần đọc nhiều nhất, 0 nếu không đếm được
     * @param failed số lần chạy hỏng
     */
    record Usage(
            long graphId,
            Language language,
            String shape,
            String sample,
            long times,
            long average,
            long longest,
            long total,
            long reads,
            long failed,
            LocalDateTime lastRun) {}

    /** Những dạng câu tốn nhất từ lúc {@code since}, cộng thời gian của mọi lần chạy, tốn nhiều đứng trước. */
    List<Usage> costliest(LocalDateTime since, int limit);
}

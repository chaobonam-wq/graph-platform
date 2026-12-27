package vn.graphplatform.algorithm.similar;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Các đỉnh giống một đỉnh cho trước.
 *
 * @param preparing việc đang tính vector, null nếu không có
 * @param failure lần tính gần nhất hỏng vì sao, null nếu không hỏng
 * @param computedAt vector được tính từ dữ liệu lúc nào, null nếu chưa tính lần nào
 * @param known đỉnh này đã có lúc tính vector. Không thì nó mới được thêm sau đó
 */
public record SimilarResult(
        Preparing preparing, String failure, LocalDateTime computedAt, boolean known, List<Similar> similar) {
    /** Lần chuẩn bị vector đang chạy: số của tác vụ và phần trăm đã xong. */
    public record Preparing(long id, int progress) {}

    /**
     * @param scores điểm ở từng mặt, thiếu những mặt không có gì để so
     * @param direct hai đỉnh nối thẳng với nhau, hoặc đồ của chúng nối với nhau, qua những quan hệ này
     * @param shared vài đỉnh mà cả hai cùng có quan hệ, đỉnh đáng chú ý đứng trước
     * @param alike vài việc cả hai làm nhiều ngang nhau
     */
    public record Similar(
            Named vertex,
            double score,
            Map<SimilarityAspect, Double> scores,
            List<Way> direct,
            List<Named> shared,
            int sharedCount,
            List<Deed> alike) {}

    /** Một đỉnh như người đọc nhìn thấy: ID, loại và tên hiển thị. */
    public record Named(Object id, String label, String name) {}

    /** @param outgoing chiều của quan hệ, nhìn từ đỉnh đang xét */
    public record Way(String relation, boolean outgoing) {}

    /** @param count đỉnh đang xét làm việc này mấy lần @param other đỉnh kia làm mấy lần */
    public record Deed(Way way, long count, long other, List<Amount> amounts) {}

    /** Giá trị trung bình của một thuộc tính số ghi trên quan hệ. */
    public record Amount(String property, double mean, double other) {}
}

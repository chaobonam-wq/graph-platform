package vn.graphplatform.algorithm.olap.embedding;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Các vector xếp ra sao trong kết quả. Dòng 0 của kết quả là chính bản mô tả này viết bằng JSON, mỗi dòng sau là vector
 * của một đỉnh, gồm ba phần:
 *
 * <ol>
 *   <li>quan hệ, dài {@link #RELATIONS}: hai đỉnh quanh mình có cùng những đỉnh khác thì hai vector cùng hướng</li>
 *   <li>hoạt động: mỗi số là một cột, {@link #UNIT} là một độ lệch chuẩn</li>
 *   <li>đặc điểm: các cột như trên, rồi tới những thuộc tính có vài lựa chọn</li>
 * </ol>
 */
public record EmbeddingLayout(
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime computedAt,
        List<Kind> kinds,
        List<Ownership> ownerships) {
    public static final int RELATIONS = 256;
    public static final int UNIT = 32;

    /**
     * Đỉnh cùng loại nằm liền nhau và có vector dài như nhau.
     *
     * @param first dòng đầu tiên của loại này
     * @param activity số cột của phần hoạt động
     * @param numbers số cột của phần đặc điểm
     * @param choices số thuộc tính có vài lựa chọn
     */
    public record Kind(String label, long first, int size, int activity, int numbers, int choices) {}

    /** Mỗi đỉnh loại {@code label} thuộc về một đỉnh loại {@code owner}, theo cạnh loại {@code relation}. */
    public record Ownership(String label, String relation, String owner) {}
}

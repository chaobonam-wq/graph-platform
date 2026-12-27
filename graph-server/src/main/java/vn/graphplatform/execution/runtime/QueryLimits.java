package vn.graphplatform.execution.runtime;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Mức dùng tối đa của một câu truy vấn. Các con số nằm trong application.properties.
 *
 * @param workers số câu chạy ngay cùng lúc, nhiều hơn thì xếp hàng
 * @param parallel thêm nhiều nhất bao nhiêu luồng giúp một câu Cypher: 0 là nửa số nhân của máy, 1 là không chia
 * @param direct mức của câu chạy ngay
 * @param task mức của câu chạy ở nền
 */
@ConfigurationProperties("graph.query")
public record QueryLimits(int workers, int parallel, Limit direct, Limit task) {
    /** Một câu được chạy lâu nhất bao nhiêu, đọc nhiều nhất và trả về nhiều nhất bao nhiêu dòng. */
    public record Limit(Duration time, long reads, int results) {}
}

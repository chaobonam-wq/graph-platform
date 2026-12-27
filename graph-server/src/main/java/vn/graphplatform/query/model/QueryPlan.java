package vn.graphplatform.query.model;

import java.util.List;

/**
 * Câu được chạy thế nào: qua những bước nào, bước nào tốn nhất.
 *
 * @param measured true là câu đã chạy và đây là số đo được (PROFILE); false là mới chỉ ước lượng, câu chưa chạy
 *     (EXPLAIN)
 * @param advice cách làm cho câu nhanh hơn, có thể rỗng
 */
public record QueryPlan(boolean measured, List<Step> steps, List<Advice> advice) {
    /**
     * @param operator tên bước theo cách gọi của Neo4j, ví dụ NodeIndexSeek
     * @param name bước này làm gì, bằng lời thường
     * @param expectedRows ước lượng số dòng đưa ra, null nếu không ước lượng được
     * @param rows số dòng đã đưa ra, null nếu câu chưa chạy; {@code reads} và {@code micros} cũng vậy
     * @param reads số đỉnh và cạnh đã đọc ở riêng bước này
     * @param micros thời gian của riêng bước này, tính bằng phần triệu giây
     * @param inner các bước của câu con nằm trong bước này
     */
    public record Step(
            String operator,
            String name,
            String detail,
            Long expectedRows,
            Long rows,
            Long reads,
            Long micros,
            List<Step> inner) {}

    /** @param script lệnh schema để làm theo lời khuyên, null nếu không có */
    public record Advice(String text, String script) {}
}

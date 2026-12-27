package vn.graphplatform.query.gremlin;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.tinkerpop.gremlin.process.traversal.util.Metrics;
import org.apache.tinkerpop.gremlin.process.traversal.util.TraversalMetrics;
import vn.graphplatform.query.model.QueryPlan;

/**
 * Đổi số đo của bước {@code profile()} thành cùng một dạng với PROFILE của Cypher, để người dùng chỉ phải học một cách
 * đọc. TinkerPop in nó thành một bảng bằng chữ, chỉ thẳng hàng trên màn hình dòng lệnh.
 */
final class GremlinProfile {
    /** Bước nào làm gì, tìm theo đoạn có trong tên bước. Đoạn dài phải đứng trước đoạn ngắn nằm trong nó. */
    private static final Map<String, String> MEANINGS = new LinkedHashMap<>();

    static {
        MEANINGS.put("LabelCount", "Lấy số đếm có sẵn");
        MEANINGS.put("GraphStep", "Tìm đỉnh hoặc cạnh để bắt đầu");
        MEANINGS.put("SearchStep", "Tìm đỉnh hoặc cạnh để bắt đầu");
        MEANINGS.put("AddVertex", "Thêm đỉnh");
        MEANINGS.put("AddEdge", "Thêm cạnh");
        MEANINGS.put("Merge", "Thêm nếu chưa có");
        MEANINGS.put("AddProperty", "Ghi thuộc tính");
        MEANINGS.put("Drop", "Xóa");
        MEANINGS.put("EdgeVertex", "Lấy đỉnh ở đầu cạnh");
        MEANINGS.put("EdgeOtherVertex", "Lấy đỉnh ở đầu cạnh");
        MEANINGS.put("VertexStep", "Đi theo cạnh");
        MEANINGS.put("ShortestPath", "Tìm đường ngắn nhất");
        MEANINGS.put("Repeat", "Lặp lại");
        MEANINGS.put("GroupCount", "Đếm theo nhóm");
        MEANINGS.put("Group", "Gom nhóm");
        MEANINGS.put("Count", "Đếm");
        MEANINGS.put("Sum", "Cộng lại");
        MEANINGS.put("Mean", "Tính trung bình");
        MEANINGS.put("Max", "Lấy lớn nhất");
        MEANINGS.put("Min", "Lấy nhỏ nhất");
        MEANINGS.put("Order", "Sắp xếp");
        MEANINGS.put("Dedup", "Bỏ trùng");
        MEANINGS.put("Range", "Lấy một phần");
        MEANINGS.put("Tail", "Lấy một phần");
        MEANINGS.put("Sample", "Lấy ngẫu nhiên");
        MEANINGS.put("Barrier", "Gom lại để làm một lượt");
        MEANINGS.put("Aggregate", "Gom lại để dùng sau");
        MEANINGS.put("SimplePath", "Bỏ đường đi vòng lại");
        MEANINGS.put("PathFilter", "Lọc theo đường đi");
        MEANINGS.put("Path", "Ghi lại đường đi");
        MEANINGS.put("Match", "Khớp mẫu");
        MEANINGS.put("Union", "Rẽ nhánh");
        MEANINGS.put("Coalesce", "Rẽ nhánh");
        MEANINGS.put("Choose", "Rẽ nhánh");
        MEANINGS.put("Optional", "Rẽ nhánh");
        MEANINGS.put("Branch", "Rẽ nhánh");
        MEANINGS.put("Propert", "Lấy thuộc tính");
        MEANINGS.put("ElementMap", "Lấy thuộc tính");
        MEANINGS.put("Project", "Chọn giá trị");
        MEANINGS.put("Select", "Chọn giá trị");
        MEANINGS.put("IdStep", "Lấy ID");
        MEANINGS.put("LabelStep", "Lấy tên loại");
        MEANINGS.put("Has", "Lọc");
        MEANINGS.put("Where", "Lọc");
        MEANINGS.put("Filter", "Lọc");
        MEANINGS.put("IsStep", "Lọc");
        MEANINGS.put("NotStep", "Lọc");
        MEANINGS.put("AndStep", "Lọc");
        MEANINGS.put("OrStep", "Lọc");
    }

    private GremlinProfile() {}

    static QueryPlan of(TraversalMetrics metrics) {
        return new QueryPlan(true, steps(metrics.getMetrics()), List.of());
    }

    private static List<QueryPlan.Step> steps(Collection<? extends Metrics> metrics) {
        return metrics.stream().map(GremlinProfile::step).toList();
    }

    private static QueryPlan.Step step(Metrics metrics) {
        // Tên có dạng VertexStep(OUT,[quen],vertex): trước ngoặc là bước, trong ngoặc là cách làm.
        String text = metrics.getName();
        int bracket = text.indexOf('(');
        String operator = bracket < 0 ? text : text.substring(0, bracket);
        String detail = bracket < 0 ? "" : text.substring(bracket + 1, Math.max(bracket + 1, text.lastIndexOf(')')));
        Long rows = metrics.getCount(TraversalMetrics.ELEMENT_COUNT_ID);
        return new QueryPlan.Step(
                operator,
                meaning(operator),
                detail,
                null,
                rows == null ? 0 : rows,
                null,
                metrics.getDuration(TimeUnit.MICROSECONDS),
                steps(metrics.getNested()));
    }

    private static String meaning(String operator) {
        return MEANINGS.entrySet().stream()
                .filter(entry -> operator.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(operator);
    }
}

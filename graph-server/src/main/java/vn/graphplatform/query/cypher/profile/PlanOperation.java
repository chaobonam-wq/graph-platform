package vn.graphplatform.query.cypher.profile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import vn.graphplatform.query.model.QueryPlan;

/**
 * Một bước của câu, để cho người dùng xem câu chạy thế nào. Khi câu chạy bằng PROFILE thì đây cũng là chỗ cộng dồn số
 * đo của bước đó.
 */
public final class PlanOperation {
    /** Các kiểu bước. Tên gọi theo Neo4j, để ai quen Neo4j thì hiểu ngay. */
    public enum Kind {
        NODE_BY_ID("NodeByIdSeek", "Lấy đỉnh theo ID"),
        NODE_BY_INDEX("NodeIndexSeek", "Tìm đỉnh nhờ chỉ mục"),
        NODE_BY_LABEL("NodeByLabelScan", "Đọc hết một loại đỉnh"),
        ALL_NODES("AllNodesScan", "Đọc hết mọi đỉnh"),
        EDGE_BY_ID("RelationshipByIdSeek", "Lấy cạnh theo ID"),
        EDGE_BY_INDEX("RelationshipIndexSeek", "Tìm cạnh nhờ chỉ mục"),
        EDGE_BY_LABEL("RelationshipTypeScan", "Đọc hết một loại cạnh"),
        ALL_EDGES("AllRelationshipsScan", "Đọc hết mọi cạnh"),
        COUNT_NODES("NodeCountFromCountStore", "Đếm đỉnh, không đọc nội dung"),
        COUNT_EDGES("RelationshipCountFromCountStore", "Đếm cạnh, không đọc nội dung"),
        ENDS("ProjectEndpoints", "Lấy hai đầu của cạnh"),
        EXPAND("Expand(All)", "Đi theo cạnh"),
        EXPAND_INTO("Expand(Into)", "Kiểm tra cạnh giữa hai đỉnh"),
        WALK("VarLengthExpand", "Đi nhiều bước"),
        SHORTEST("ShortestPath", "Tìm đường ngắn nhất"),
        FILTER("Filter", "Lọc"),
        NAME_PATH("ProjectPath", "Ghép đường đi"),
        PROJECT("Projection", "Tính các cột"),
        GROUP("EagerAggregation", "Gộp nhóm"),
        DISTINCT("Distinct", "Bỏ dòng trùng"),
        SORT("Sort", "Sắp xếp"),
        TOP("Top", "Sắp xếp, giữ những dòng đứng đầu"),
        LIMIT("Limit", "Bỏ bớt dòng"),
        RETURN("ProduceResults", "Trả kết quả"),
        UNWIND("Unwind", "Tách danh sách thành dòng"),
        CALL("Apply", "Chạy câu con cho từng dòng"),
        PROCEDURE("ProcedureCall", "Lấy danh sách tên"),
        CREATE("Create", "Thêm"),
        MERGE("Merge", "Tìm, chưa có thì thêm"),
        SET("SetProperty", "Sửa thuộc tính"),
        DELETE("Delete", "Xóa"),
        UNION("Union", "Một phần của UNION");

        private final String operator;
        private final String text;

        Kind(String operator, String text) {
            this.operator = operator;
            this.text = text;
        }
    }

    private final Kind kind;
    private final String detail;
    private final Double expected;
    private final List<PlanOperation> inner = new ArrayList<>();
    private long rows;
    private long reads;
    private long nanos;

    /** @param expected ước lượng số dòng đưa ra, null nếu không ước lượng được */
    public PlanOperation(Kind kind, String detail, Double expected) {
        this.kind = kind;
        this.detail = detail;
        this.expected = expected;
    }

    /** Bước cuối của danh sách này đưa ra khoảng bao nhiêu dòng. */
    public static double last(List<PlanOperation> operations, double otherwise) {
        return operations.isEmpty() || operations.getLast().expected == null
                ? otherwise
                : operations.getLast().expected;
    }

    /** Vừa đưa ra một dòng. */
    public void out() {
        rows++;
    }

    /** Đếm mọi dòng mà bước này đưa cho {@code next}. */
    public <T> Predicate<T> countingRows(Predicate<T> next) {
        return row -> {
            out();
            return next.test(row);
        };
    }

    public void spent(long reads, long nanos) {
        this.reads += reads;
        this.nanos += nanos;
    }

    /** Nơi ghi các bước của câu con nằm trong bước này. */
    public List<PlanOperation> inner() {
        return inner;
    }

    public QueryPlan.Step show(boolean measured) {
        return new QueryPlan.Step(
                kind.operator,
                kind.text,
                detail,
                expected == null ? null : Math.round(expected),
                measured ? rows : null,
                measured ? reads : null,
                measured ? nanos / 1000 : null,
                inner.stream().map(step -> step.show(measured)).toList());
    }
}

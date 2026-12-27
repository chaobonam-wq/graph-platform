package vn.graphplatform.query.cypher.plan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.SearchEstimate;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;

/** Ước lượng việc tìm trong kho theo loại và theo những điều kiện mà chỉ mục có thể giúp. */
final class AccessPathEstimator {
    /**
     * Chi phí để đọc một dòng khi đọc liền một mạch, và khi phải nhảy tới từng đỉnh. Đo bằng SpeedCheck rồi làm tròn.
     */
    static final double SCAN_COST = 1.5;

    static final double POINT_COST = 3;
    /** Mỗi lần tìm cả loại tốn thêm chừng này, để dữ liệu ít thì vẫn ưu tiên chỉ mục. */
    private static final double START_COST = 20;

    private final LimitedGraphSession data;
    private final Function<Expr, Object> constants;

    /** @param constants tính một biểu thức không dùng biến nào, null là chưa tính được */
    AccessPathEstimator(LimitedGraphSession data, Function<Expr, Object> constants) {
        this.data = data;
        this.constants = constants;
    }

    /** Tìm trong những loại này, với những điều kiện này. */
    AccessPath estimate(List<? extends Label> labels, List<Hint> hints) {
        for (Hint hint : hints) {
            if (hint.key().equals(MatchPlan.ID)) {
                return byId(hint);
            }
        }
        List<Condition> conditions = knownConditions(hints);
        double rows = 0;
        double reads = 0;
        double cost = START_COST;
        Index used = null;
        boolean direct = !labels.isEmpty();
        for (Label label : labels) {
            LabelPath path = pathIn(label, conditions, hints);
            rows += path.rows;
            reads += path.reads;
            cost += path.cost;
            direct &= path.direct;
            used = path.index == null ? used : path.index;
        }
        Set<Expr> counted =
                labels.isEmpty() ? Set.of() : hints.stream().map(Hint::source).collect(Collectors.toSet());
        return new AccessPath(rows, reads, cost, used, direct, counted);
    }

    private AccessPath byId(Hint hint) {
        double size = 1;
        if (hint.operator() == Operator.IN && constant(hint.value()) instanceof Collection<?> items) {
            size = items.size();
        }
        return new AccessPath(size, size, size * POINT_COST, null, true, Set.of(hint.source()));
    }

    /** Những điều kiện đã biết giá trị ngay từ lúc này, nên hỏi được kho số thật. */
    private List<Condition> knownConditions(List<Hint> hints) {
        List<Condition> conditions = new ArrayList<>();
        for (Hint hint : hints) {
            Object value = constant(hint.value());
            if (value != null && (hint.operator() != Operator.IN || value instanceof Collection<?>)) {
                hint.condition(data.schema(), value).ifPresent(conditions::add);
            }
        }
        return conditions;
    }

    private Object constant(Expr expr) {
        return ExprVariables.of(expr).isEmpty() ? constants.apply(expr) : null;
    }

    /** Phần của một loại trong {@link AccessPath}. */
    private record LabelPath(double rows, double reads, double cost, Index index, boolean direct) {}

    private LabelPath pathIn(Label label, List<Condition> conditions, List<Hint> hints) {
        SearchEstimate estimate = data.estimate(label, conditions);
        Index index = estimate.index();
        double reads = estimate.rows();
        if (index == null && !estimate.key()) {
            // Giá trị chỉ biết khi chạy, ví dụ lấy từ dòng trước: đoán theo kiểu chỉ mục.
            index = usableIndex(label, hints);
            if (index != null) {
                reads = index.type() == Index.Type.UNIQUE ? 1 : Math.sqrt(reads);
            }
        }
        boolean direct = estimate.key() || exact(label, hints);
        if (direct) {
            reads = Math.min(1, reads);
        }
        double cost = reads * (index != null || direct ? POINT_COST : SCAN_COST);
        double rows = filtered(reads, coveredKeys(label, index, direct), hints);
        return new LabelPath(rows, reads, cost, index, direct);
    }

    /** Những thuộc tính mà cách tìm này đã xét xong. */
    private static List<String> coveredKeys(Label label, Index index, boolean direct) {
        if (direct) {
            return label.keys();
        }
        return index == null ? List.of() : index.fields();
    }

    /** Những điều kiện mà chỉ mục không giúp thì được lọc ngay lúc đọc, nên cũng làm bớt dòng. */
    private static double filtered(double reads, List<String> coveredKeys, List<Hint> hints) {
        double rows = reads;
        for (Hint hint : hints) {
            if (!coveredKeys.contains(hint.key())) {
                rows *= guessedShare(hint.operator());
            }
        }
        return rows;
    }

    /** Không có chỉ mục để hỏi thì đoán xem điều kiện giữ lại bao nhiêu phần. */
    private static double guessedShare(Operator operator) {
        return switch (operator) {
            case LT, LTE, GT, GTE -> 0.3;
            case IN -> 0.2;
            default -> 0.1;
        };
    }

    /** Điều kiện nói rõ mọi khóa chính nên chỉ có thể là một đỉnh. */
    static boolean exact(Label label, List<Hint> hints) {
        return label instanceof VertexLabel vertex
                && !vertex.primaryKeys().isEmpty()
                && vertex.primaryKeys().stream().allMatch(key -> hasHint(hints, key, AccessPathEstimator::equality));
    }

    private static Index usableIndex(Label label, List<Hint> hints) {
        return label.propertyIndexes().stream()
                .filter(index -> index.status() == Status.CREATED)
                .filter(index -> helps(index, hints))
                .findFirst()
                .orElse(null);
    }

    private static boolean helps(Index index, List<Hint> hints) {
        String first = index.fields().getFirst();
        return switch (index.type()) {
            case UNIQUE ->
                index.fields().stream().allMatch(field -> hasHint(hints, field, AccessPathEstimator::equality));
            case SEARCH -> hasHint(hints, first, operator -> operator == Operator.SEARCH);
            case SECONDARY ->
                hasHint(
                        hints,
                        first,
                        operator -> equality(operator) || operator == Operator.IN || operator == Operator.CONTAINS);
            case RANGE, SHARD -> hasHint(hints, first, operator -> operator != Operator.SEARCH);
        };
    }

    private static boolean equality(Operator operator) {
        return operator == Operator.EQ;
    }

    private static boolean hasHint(List<Hint> hints, String key, Predicate<Operator> wanted) {
        return hints.stream().anyMatch(hint -> hint.key().equals(key) && wanted.test(hint.operator()));
    }
}

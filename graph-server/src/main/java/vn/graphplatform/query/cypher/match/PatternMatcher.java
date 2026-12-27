package vn.graphplatform.query.cypher.match;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.plan.MatchPlan.Expand;
import vn.graphplatform.query.cypher.plan.MatchPlan.Filter;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindEdge;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindNode;
import vn.graphplatform.query.cypher.plan.MatchPlan.NamePath;
import vn.graphplatform.query.cypher.plan.MatchPlan.Shortest;
import vn.graphplatform.query.cypher.plan.MatchPlan.Step;
import vn.graphplatform.query.cypher.plan.Planner;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.ProfileMeter;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.shared.error.DomainException;

/**
 * Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của {@link MatchPlan}: thử một cách, đi tiếp, rồi quay lại thử
 * cách khác (Backtracking). Bên nhận trả về false thì dừng ngay, nên câu có LIMIT không đọc thừa.
 *
 * <p>Đường đi khi đọc code: {@link #match} làm từng bước của kế hoạch; mỗi kiểu bước có lớp riêng: {@link StartFinder},
 * {@link EdgeWalker}, {@link ShortestPathFinder}. Chạy nhiều luồng thì đi qua {@link SearchSplitter}.
 */
public final class PatternMatcher {
    private final ExpressionEvaluator evaluator;
    private final ProfileMeter profileMeter;
    private final Planner planner;
    private final StartFinder starts;
    private final EdgeWalker walker;
    private final ShortestPathFinder shortestPaths;
    private final SearchSplitter splitter;

    private final Map<Expr.Subquery, MatchPlan> plans = new IdentityHashMap<>();
    /**
     * Kế hoạch của các câu con, dùng chung cho mọi luồng cùng làm một câu, để luồng nào cũng tìm theo cùng một thứ tự.
     */
    private final Map<Expr.Subquery, MatchPlan> sharedPlans;

    /** @param profileMeter đo từng bước, null là không cần */
    public PatternMatcher(LimitedGraphSession data, ExpressionEvaluator evaluator, ProfileMeter profileMeter) {
        this(data, evaluator, profileMeter, Collections.synchronizedMap(new IdentityHashMap<>()));
    }

    /** Cho một luồng giúp việc. */
    public PatternMatcher(PatternMatcher lead, LimitedGraphSession data, ExpressionEvaluator evaluator) {
        this(data, evaluator, null, lead.sharedPlans);
    }

    private PatternMatcher(
            LimitedGraphSession data,
            ExpressionEvaluator evaluator,
            ProfileMeter profileMeter,
            Map<Expr.Subquery, MatchPlan> sharedPlans) {
        this.evaluator = evaluator;
        this.profileMeter = profileMeter;
        this.sharedPlans = sharedPlans;
        this.planner = new Planner(data, this::constant);
        this.starts = new StartFinder(data, evaluator);
        this.walker = new EdgeWalker(data, evaluator);
        this.shortestPaths = new ShortestPathFinder(walker, evaluator);
        this.splitter = new SearchSplitter(this, starts, walker, data);
    }

    /** Tính trước một giá trị viết sẵn trong câu. Tính lỗi thì thôi: lỗi đó sẽ hiện ra khi câu chạy tới. */
    private Object constant(Expr expr) {
        try {
            return evaluator.value(expr, Row.EMPTY);
        } catch (DomainException e) {
            return null;
        }
    }

    public Planner planner() {
        return planner;
    }

    public SearchSplitter splitter() {
        return splitter;
    }

    /** Đưa cho {@code found} từng dòng tìm được. Trả về false nếu bên nhận bảo dừng. */
    public boolean match(MatchPlan plan, Row row, Predicate<Row> found) {
        return runFrom(plan, 0, row, found);
    }

    /** @param at làm từ bước này của kế hoạch */
    boolean runFrom(MatchPlan plan, int at, Row row, Predicate<Row> found) {
        if (at == plan.steps().size()) {
            return found.test(row);
        }
        Step step = plan.steps().get(at);
        Predicate<Row> next = more -> runFrom(plan, at + 1, more, found);
        if (profileMeter == null) {
            return take(step, row, next);
        }
        PlanOperation operation = plan.operations().get(at);
        return profileMeter.in(operation, () -> take(step, row, operation.countingRows(next)));
    }

    /** Làm một bước từ dòng này, đưa cho {@code next} từng dòng ra được. */
    boolean take(Step step, Row row, Predicate<Row> next) {
        return switch (step) {
            case Filter filter -> !evaluator.test(filter.condition(), row) || next.test(row);
            case FindNode find -> starts.findNode(find, row, next);
            case FindEdge find -> starts.findEdge(find, row, next);
            case Expand expand -> walker.follow(expand, MatchPlace.start(row), null, next);
            case Shortest shortest -> shortestPaths.find(shortest, row, next);
            case NamePath path -> next.test(PathBinder.bindPath(path.pattern(), row));
        };
    }

    // ---- Mẫu nằm trong biểu thức ----

    /** Trả lời {@code EXISTS { … }}, {@code COUNT { … }}, {@code [(a)-->(b) | b.tên]}… cho một dòng. */
    public Object answer(Expr.Subquery subquery, Row row) {
        MatchPlan plan = planOf(subquery, row);
        return switch (subquery.ask()) {
            case PREDICATE, EXISTS -> !match(plan, row, any -> false);
            case COUNT -> count(plan, row);
            case LIST, PATHS -> list(plan, row, subquery.result());
        };
    }

    private long count(MatchPlan plan, Row row) {
        long[] count = {0};
        match(plan, row, any -> ++count[0] > 0);
        return count[0];
    }

    private List<Object> list(MatchPlan plan, Row row, Expr result) {
        List<Object> results = new ArrayList<>();
        match(plan, row, found -> results.add(evaluator.value(result, found)));
        check(results.size() <= CypherValues.LONGEST, "Danh sách dài hơn %d phần tử", CypherValues.LONGEST);
        return results;
    }

    private MatchPlan planOf(Expr.Subquery subquery, Row row) {
        MatchPlan known = plans.get(subquery);
        if (known != null) {
            return known;
        }
        MatchPlan plan = sharedPlans.computeIfAbsent(subquery, _ -> choosePlan(subquery, row));
        plans.put(subquery, plan);
        return plan;
    }

    private MatchPlan choosePlan(Expr.Subquery subquery, Row row) {
        if (profileMeter == null) {
            return planner.plan(subquery.patterns(), subquery.where(), row::has);
        }
        MatchPlan plan = planner.explain(subquery.patterns(), subquery.where(), row::has, 1);
        profileMeter.now().inner().addAll(plan.operations());
        return plan;
    }
}

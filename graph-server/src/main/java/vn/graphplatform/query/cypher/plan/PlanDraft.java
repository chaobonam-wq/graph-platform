package vn.graphplatform.query.cypher.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.query.cypher.plan.MatchPlan.Expand;
import vn.graphplatform.query.cypher.plan.MatchPlan.Filter;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindEdge;
import vn.graphplatform.query.cypher.plan.MatchPlan.FindNode;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.plan.MatchPlan.NamePath;
import vn.graphplatform.query.cypher.plan.MatchPlan.Step;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.cypher.syntax.ExprVariables;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;

/**
 * Một bản kế hoạch đang viết dở: đã biết những biến nào, còn những cạnh và điều kiện nào chưa xét. Muốn thử một hướng
 * thì chép ra bản khác rồi viết tiếp trên đó.
 */
final class PlanDraft {
    /** Mẫu nhiều cạnh hơn thế này thì không thử mọi cách nữa, vì số cách tăng rất nhanh. */
    private static final int MOST_TRIED_HOPS = 10;

    /** Tìm đường ngắn nhất phải đi qua nhiều đỉnh mà không biết trước là bao nhiêu, nên coi như tốn chừng này. */
    private static final double SHORTEST_COST = 500;

    private static final double FILTER_COST = 0.2;

    private final Schema schema;
    private final CostEstimator estimator;
    /** Null là không ai cần lời khuyên. */
    private final PlanAdvisor advisor;

    private final List<Pattern> patterns;
    private final List<Pattern.Node> nodes = new ArrayList<>();
    /** Biến này là đỉnh thuộc những loại nào, thiếu là không biết. */
    private final Map<String, List<String>> types = new HashMap<>();
    /**
     * Biến này đã tìm được bằng cách nào thì chắc chắn chỉ có thể thuộc những loại này, nên không phải kiểm tra loại
     * nữa.
     */
    private final Map<String, Set<String>> certainLabels = new HashMap<>();

    /** Những cạnh của mẫu chưa đi. */
    private final List<Hop> hops = new ArrayList<>();
    /** Biến của mẫu này còn chưa có giá trị. */
    private final Set<String> unknown = new HashSet<>();
    /** Những điều kiện chưa xét. */
    private final List<Expr> waiting = new ArrayList<>();

    private final List<String> usedEdges = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    /** Mô tả của từng bước, null nếu không ai cần. */
    private final List<PlanOperation> operations;
    /** Những điều kiện đã được tính vào số dòng, dù chưa xét. */
    private final Set<Expr> counted = new HashSet<>();

    private final boolean measured;
    private double rows = 1;
    private double cost;

    /**
     * @param where điều kiện của câu, null là không có
     * @param bound biến nào đã có giá trị từ trước
     * @param rowsBefore số dòng đang có, null là không cần ước lượng và mô tả
     */
    PlanDraft(Planner.Tools tools, List<Pattern> patterns, Expr where, Predicate<String> bound, Double rowsBefore) {
        this.schema = tools.schema();
        this.estimator = tools.estimator();
        this.advisor = rowsBefore == null ? null : tools.advisor();
        this.patterns = patterns;
        this.operations = rowsBefore == null ? null : new ArrayList<>();
        this.measured = rowsBefore != null;
        if (rowsBefore != null) {
            rows = rowsBefore;
        }
        for (Pattern pattern : patterns) {
            addPattern(pattern, bound);
        }
        addConditions(where);
    }

    /** Bản chép để thử: có tính chi phí nhưng không mô tả. */
    private PlanDraft(PlanDraft other) {
        this.schema = other.schema;
        this.estimator = other.estimator;
        this.advisor = null;
        this.patterns = other.patterns;
        this.operations = null;
        this.measured = true;
        this.rows = other.rows;
        this.cost = other.cost;
        nodes.addAll(other.nodes);
        types.putAll(other.types);
        certainLabels.putAll(other.certainLabels);
        hops.addAll(other.hops);
        unknown.addAll(other.unknown);
        waiting.addAll(other.waiting);
        usedEdges.addAll(other.usedEdges);
        counted.addAll(other.counted);
    }

    private void addPattern(Pattern pattern, Predicate<String> bound) {
        nodes.addAll(pattern.nodes());
        for (Pattern.Node node : pattern.nodes()) {
            addVariable(node.variable(), node.labels(), node.properties(), bound);
            if (!node.labels().isEmpty()) {
                types.putIfAbsent(node.variable(), node.labels());
            }
        }
        for (int i = 0; i < pattern.edges().size(); i++) {
            Pattern.Edge edge = pattern.edges().get(i);
            Pattern.Node left = pattern.nodes().get(i);
            Pattern.Node right = pattern.nodes().get(i + 1);
            hops.add(new Hop(edge, familyOf(edge.labels()), left, right, pattern));
            // Cạnh nhiều bước thì điều kiện áp dụng cho từng cạnh, nên được kiểm tra trong lúc đi.
            if (edge.many()) {
                unknown.add(edge.variable());
            } else {
                addVariable(edge.variable(), edge.labels(), edge.properties(), bound);
            }
        }
        if (pattern.variable() != null) {
            unknown.add(pattern.variable());
        }
    }

    /** Các loại này cùng mọi loại con. */
    private List<String> familyOf(List<String> edgeLabels) {
        return edgeLabels.stream()
                .flatMap(label -> schema.family(schema.edgeLabel(label)).stream())
                .map(EdgeLabel::name)
                .distinct()
                .toList();
    }

    /** Loại và thuộc tính viết ngay trong mẫu cũng là điều kiện, như viết ở WHERE. */
    private void addVariable(
            String variable, List<String> labels, Map<String, Expr> properties, Predicate<String> bound) {
        Expr self = new Expr.Variable(variable);
        if (bound.test(variable)) {
            waiting.add(new Expr.UnaryOf(Expr.Unary.IS_NOT_NULL, self));
        } else {
            unknown.add(variable);
        }
        if (!labels.isEmpty()) {
            waiting.add(new Expr.HasLabel(self, labels));
        }
        properties.forEach(
                (key, value) -> waiting.add(new Expr.BinaryOf(Expr.Binary.EQ, new Expr.PropertyOf(self, key), value)));
    }

    /** Tách các vế nối bằng AND ra, để vế nào xét được thì xét sớm. */
    private void addConditions(Expr where) {
        if (where instanceof Expr.BinaryOf(Expr.Binary operator, Expr left, Expr right)
                && operator == Expr.Binary.AND) {
            addConditions(left);
            addConditions(right);
        } else if (where != null) {
            waiting.add(where);
        }
    }

    // ---- Chọn đường ----

    MatchPlan complete() {
        applyReadyConditions();
        followHops();
        while (nodes.stream().anyMatch(node -> unknown.contains(node.variable()))) {
            begin(chooseStart());
            followHops();
        }
        for (Pattern pattern : patterns) {
            if (pattern.variable() != null) {
                addStep(new NamePath(pattern), Kind.NAME_PATH, pattern.variable());
                unknown.remove(pattern.variable());
            }
        }
        applyReadyConditions();
        return new MatchPlan(List.copyOf(steps), operations);
    }

    /** Đi tiếp từ những đỉnh đã biết cho tới khi không còn cạnh nào đi được. */
    private void followHops() {
        while (true) {
            List<Hop> ready = hops.stream().filter(hop -> priority(hop) > 0).toList();
            if (ready.isEmpty()) {
                return;
            }
            follow(chooseHop(ready));
        }
    }

    private Hop chooseHop(List<Hop> ready) {
        if (ready.size() == 1) {
            return ready.getFirst();
        }
        if (hops.size() > MOST_TRIED_HOPS) {
            return ready.stream().max(Comparator.comparingInt(this::priority)).orElseThrow();
        }
        return cheapest(ready, PlanDraft::follow);
    }

    /** Nên đi theo cạnh này tới mức nào nếu không tính chi phí: 0 là chưa đi được, càng lớn càng nên đi trước. */
    private int priority(Hop hop) {
        boolean left = !unknown.contains(hop.left().variable());
        boolean right = !unknown.contains(hop.right().variable());
        if (hop.shortest()) {
            return left && right ? 1 : 0;
        }
        if (!left && !right) {
            return 0;
        }
        int knownEnds = left && right ? 2 : 1;
        return hop.edge().many() ? knownEnds : knownEnds + 2;
    }

    private SearchStart chooseStart() {
        List<SearchStart> starts = possibleStarts();
        if (starts.size() == 1) {
            return starts.getFirst();
        }
        for (SearchStart start : starts) {
            if (findsOne(start)) {
                return start;
            }
        }
        boolean tryWholePattern = hops.size() <= MOST_TRIED_HOPS;
        return cheapest(starts, (draft, start) -> {
            draft.begin(start);
            if (tryWholePattern) {
                draft.followHops();
            }
        });
    }

    private List<SearchStart> possibleStarts() {
        List<SearchStart> starts = new ArrayList<>();
        for (Pattern.Node node : nodes) {
            if (unknown.contains(node.variable())) {
                starts.add(SearchStart.atNode(node, hints(node.variable())));
            }
        }
        for (Hop hop : hops) {
            if (!hop.edge().many()) {
                String variable = hop.edge().variable();
                starts.add(SearchStart.atEdge(hop, hints(variable), !unknown.contains(variable)));
            }
        }
        return starts;
    }

    /** Những điều kiện giúp tìm ra biến này, mà giá trị cần so đã biết. */
    private List<Hint> hints(String variable) {
        return waiting.stream()
                .map(condition -> IndexHints.of(schema, condition, variable))
                .filter(hint -> hint != null && ready(hint.value()))
                .toList();
    }

    /** Chắc chắn chỉ ra một kết quả, nên không cần so với cách nào khác. */
    private boolean findsOne(SearchStart start) {
        boolean oneId = start.hints().stream()
                .anyMatch(hint -> hint.key().equals(MatchPlan.ID) && hint.operator() == Operator.EQ);
        if (start.known() || oneId) {
            return true;
        }
        return start.isNode()
                && start.labels().size() == 1
                && AccessPathEstimator.exact(schema.vertexLabel(start.labels().getFirst()), start.hints());
    }

    /** Đi thử từng hướng trên một bản chép, rồi lấy hướng ít tốn nhất. */
    private <T> T cheapest(List<T> options, BiConsumer<PlanDraft, T> take) {
        T best = null;
        double least = Double.POSITIVE_INFINITY;
        for (T option : options) {
            PlanDraft trial = new PlanDraft(this);
            take.accept(trial, option);
            double total = trial.cost + trial.rows;
            if (best == null || total < least) {
                least = total;
                best = option;
            }
        }
        return best;
    }

    // ---- Thêm bước ----

    private void begin(SearchStart start) {
        AccessPath path = measured && !start.known() ? measure(start) : null;
        if (start.isNode()) {
            findNode(start, path);
        } else {
            findEdge(start, path);
        }
        applyReadyConditions();
    }

    private AccessPath measure(SearchStart start) {
        AccessPath path = estimator.accessPath(start);
        if (advisor != null) {
            if (steps.stream().anyMatch(step -> step instanceof FindNode || step instanceof FindEdge)) {
                advisor.adviseDisconnected(start);
            }
            advisor.adviseSlowStart(start, path, waiting);
        }
        cost += rows * path.cost();
        rows = Math.min(CostEstimator.MOST, rows * path.rows());
        counted.addAll(path.counted());
        return path;
    }

    private void findNode(SearchStart start, AccessPath path) {
        if (!start.byId() && !start.labels().isEmpty()) {
            certainLabels.put(start.variable(), Set.copyOf(start.labels()));
        }
        addStep(new FindNode(start.node(), start.hints()), start.kind(path), start.text() + indexName(path));
        unknown.remove(start.variable());
    }

    private void findEdge(SearchStart start, AccessPath path) {
        Hop hop = start.hop();
        FindEdge step = new FindEdge(
                hop.edge(),
                hop.labels(),
                hop.left(),
                hop.right(),
                start.known(),
                start.hints(),
                List.copyOf(usedEdges));
        addStep(step, start.kind(path), hop.text() + indexName(path));
        if (!start.byId() && !start.known()) {
            learnLabels(hop);
        }
        markFollowed(hop);
    }

    private static String indexName(AccessPath path) {
        return path == null || path.index() == null
                ? ""
                : ", chỉ mục '" + path.index().name() + "'";
    }

    private void follow(Hop hop) {
        if (hop.shortest()) {
            findShortest(hop);
        } else {
            expand(hop);
        }
        markFollowed(hop);
        applyReadyConditions();
    }

    private void findShortest(Hop hop) {
        cost += rows * SHORTEST_COST;
        List<Expr> conditions = takeConditionsAbout(ShortestPlanner.ownVariables(hop));
        addStep(
                ShortestPlanner.plan(hop, conditions, List.copyOf(usedEdges)),
                Kind.SHORTEST,
                ShortestPlanner.describe(hop, conditions));
    }

    /** Lấy ra những điều kiện có nhắc tới các biến này, và không cần thêm biến nào chưa biết. */
    private List<Expr> takeConditionsAbout(Set<String> own) {
        List<Expr> taken = new ArrayList<>();
        for (Expr condition : waiting) {
            Set<String> names = ExprVariables.of(condition);
            boolean missingOther = names.stream().anyMatch(name -> unknown.contains(name) && !own.contains(name));
            if (!Collections.disjoint(names, own) && !missingOther) {
                taken.add(condition);
            }
        }
        waiting.removeAll(taken);
        return taken;
    }

    private void expand(Hop hop) {
        Pattern.Edge edge = hop.edge();
        boolean backward = unknown.contains(hop.left().variable());
        boolean into = !backward && !unknown.contains(hop.right().variable());
        if (!edge.many() && unknown.contains(edge.variable())) {
            learnLabels(hop);
        }
        if (measured) {
            CostEstimator.Walk walk = estimator.walk(hop, backward, into, types);
            cost = Math.min(CostEstimator.MOST, cost + rows * walk.cost());
            rows = Math.min(CostEstimator.MOST, rows * walk.ends());
        }
        Pattern.Node from = backward ? hop.right() : hop.left();
        Pattern.Node to = backward ? hop.left() : hop.right();
        addStep(
                new Expand(edge, hop.labels(), from, to, backward, into, List.copyOf(usedEdges)),
                expandKind(edge, into),
                hop.text());
        if (advisor != null) {
            advisor.adviseUnlimitedWalk(hop);
        }
    }

    private static Kind expandKind(Pattern.Edge edge, boolean into) {
        if (edge.many()) {
            return Kind.WALK;
        }
        return into ? Kind.EXPAND_INTO : Kind.EXPAND;
    }

    private void markFollowed(Hop hop) {
        unknown.remove(hop.edge().variable());
        unknown.remove(hop.left().variable());
        unknown.remove(hop.right().variable());
        usedEdges.add(hop.edge().variable());
        hops.remove(hop);
    }

    /** Cạnh này lấy ra từ kho theo loại và chiều trong mẫu, nên biết chắc loại của nó, và loại của đỉnh ở hai đầu. */
    private void learnLabels(Hop hop) {
        if (!hop.labels().isEmpty()) {
            certainLabels.put(hop.edge().variable(), Set.copyOf(hop.labels()));
        }
        Set<String> left = new HashSet<>();
        Set<String> right = new HashSet<>();
        for (EdgeLabel label : estimator.edgeLabels(hop.labels())) {
            if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
                continue;
            }
            if (hop.edge().direction() != Direction.IN) {
                left.add(label.sourceLabel());
                right.add(label.targetLabel());
            }
            if (hop.edge().direction() != Direction.OUT) {
                left.add(label.targetLabel());
                right.add(label.sourceLabel());
            }
        }
        certainLabels.putIfAbsent(hop.left().variable(), left);
        certainLabels.putIfAbsent(hop.right().variable(), right);
    }

    // ---- Điều kiện ----

    /** Điều kiện nào đã đủ biến thì xét ngay, để không đi tiếp từ những chỗ chắc chắn không khớp. */
    private void applyReadyConditions() {
        for (Iterator<Expr> conditions = waiting.iterator(); conditions.hasNext(); ) {
            Expr condition = conditions.next();
            if (!ready(condition)) {
                continue;
            }
            conditions.remove();
            if (alreadyCertain(condition)) {
                continue;
            }
            if (measured) {
                cost += rows * FILTER_COST;
                rows *= estimator.selectivity(condition, types, counted);
            }
            addStep(new Filter(condition), Kind.FILTER, operations == null ? null : describe(condition));
        }
    }

    private boolean ready(Expr expr) {
        return ExprVariables.of(expr).stream().noneMatch(unknown::contains);
    }

    /** Điều kiện về loại mà cách tìm đã bảo đảm rồi. */
    private boolean alreadyCertain(Expr condition) {
        return condition instanceof Expr.HasLabel(Expr.Variable(String name), List<String> labels)
                && certainLabels.containsKey(name)
                && labels.containsAll(certainLabels.get(name));
    }

    private static String describe(Expr condition) {
        if (condition instanceof Expr.UnaryOf(Expr.Unary operator, Expr.Variable(String name))
                && operator == Expr.Unary.IS_NOT_NULL) {
            return "đã có " + (Pattern.named(name) ? name : "đỉnh này");
        }
        return ExprText.of(condition);
    }

    private void addStep(Step step, Kind kind, String detail) {
        steps.add(step);
        if (operations != null) {
            operations.add(new PlanOperation(kind, detail, rows));
        }
    }
}

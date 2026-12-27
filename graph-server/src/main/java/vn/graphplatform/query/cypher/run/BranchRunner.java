package vn.graphplatform.query.cypher.run;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.ParallelExecutor;
import vn.graphplatform.query.cypher.eval.Evaluator;
import vn.graphplatform.query.cypher.match.MatchPlace;
import vn.graphplatform.query.cypher.match.SearchSplitter;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.plan.MatchPlan;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Làm các nhánh của một đoạn câu trên luồng đang chạy. Luồng nào cũng đi sâu dần như khi chỉ có một luồng, nhưng giữ
 * riêng một chồng những nhánh chưa đi. Lúc có luồng khác rảnh thì nó giao cả chồng đó ra, và chia nhỏ những nhánh ở
 * đáy, vì đó thường là những nhánh nặng nhất.
 *
 * <p>Mọi luồng dùng chung một đối tượng này; đồ nghề riêng của từng luồng là {@link QueryPipeline} đưa vào mỗi lần gọi.
 */
final class BranchRunner {
    /** Đọc cả một loại thì chia nhiều nhất chừng này khúc. */
    private static final int MOST_PARTS = 128;
    /**
     * Giao nhiều nhất chừng này nhánh của một đỉnh; đỉnh còn nhiều cạnh hơn nữa thì cắt phần còn lại thành từng khúc.
     */
    static final int MOST_BRANCHES = 1024;
    /** Đã thử chia chừng này lần mà lần nào cũng quá ít dữ liệu thì thôi, vì mỗi lần thử phải hỏi kho. */
    private static final int MOST_FAILED_SPLITS = 4;

    private final List<Clause> clauses;
    /** Lệnh MATCH cuối cùng của đoạn. */
    private final int lastMatch;

    private final AtomicInteger failedSplits = new AtomicInteger();

    BranchRunner(List<Clause> clauses) {
        this.clauses = clauses;
        this.lastMatch = IntStream.range(0, clauses.size())
                .filter(at -> clauses.get(at) instanceof Clause.Match)
                .max()
                .orElseThrow();
    }

    /** Những nhánh cùng mọc ra từ một nhánh, đọc tới đâu đưa ra tới đó. */
    private final class Siblings implements AutoCloseable {
        private final QueryPipeline tools;
        /** Null là những nhánh này được giao cho, không mọc ra từ đâu cả. */
        private final Branch parent;

        private final Stream<Branch> source;
        private final Iterator<Branch> branches;

        Siblings(QueryPipeline tools, Branch parent, Stream<Branch> source) {
            this.tools = tools;
            this.parent = parent;
            this.source = source;
            this.branches = source.iterator();
        }

        /** Lấy hết những nhánh còn lại. */
        List<Branch> takeRemaining() {
            MatchPlan plan = parent == null ? null : tools.plan(clauses.get(parent.clause()));
            boolean cuttable = plan != null && SearchSplitter.followsEdges(plan, parent.place());
            List<Branch> remaining = new ArrayList<>();
            while ((!cuttable || remaining.size() < MOST_BRANCHES) && branches.hasNext()) {
                remaining.add(branches.next());
            }
            if (cuttable && remaining.size() == MOST_BRANCHES) {
                Relationship latest =
                        SearchSplitter.edgeBetween(plan, parent.place(), placeInParent(remaining.getLast()));
                remaining.addAll(
                        branchesAt(parent, splitter(tools).splitRemaining(plan, parent.place(), latest, MOST_PARTS)));
            }
            return remaining;
        }

        /** Nhánh con đã sang mệnh đề sau thì đổi về chỗ tương ứng trong lệnh MATCH của nhánh cha. */
        private MatchPlace placeInParent(Branch child) {
            return child.clause() == parent.clause()
                    ? child.place()
                    : parent.place().passed(child.row());
        }

        @Override
        public void close() {
            source.close();
        }
    }

    /**
     * Làm những nhánh này tới hết đoạn. Có luồng khác rảnh thì dừng lại và để phần còn lại trên bàn.
     *
     * @return false là không cần thêm dòng nào nữa
     */
    boolean run(QueryPipeline tools, List<Branch> given, ParallelExecutor.Desk<List<Branch>> desk) {
        Deque<Siblings> stack = new ArrayDeque<>();
        stack.push(new Siblings(tools, null, given.stream()));
        try {
            // Luôn làm ít nhất một bước rồi mới nhả việc, để lần giao nào cũng đi được thêm.
            for (boolean begun = false; !stack.isEmpty(); begun = true) {
                if (begun && desk.hungry()) {
                    desk.leave(divide(stack, desk.parts()));
                    return true;
                }
                if (!stack.peek().branches.hasNext()) {
                    stack.pop().close();
                } else if (!goDeeper(tools, stack.peek().branches.next(), stack)) {
                    return false;
                }
            }
            return true;
        } finally {
            stack.forEach(Siblings::close);
        }
    }

    /** Đi tiếp nhánh này: làm nốt nếu chỉ còn ít việc, không thì xếp các nhánh con lên đầu chồng. */
    private boolean goDeeper(QueryPipeline tools, Branch branch, Deque<Siblings> stack) {
        if (isOnLastEdge(tools, branch)) {
            List<MatchPlace> remaining = followLastEdges(tools, branch);
            if (remaining != null && !remaining.isEmpty()) {
                stack.push(new Siblings(tools, null, branchesAt(branch, remaining).stream()));
            }
            return remaining != null;
        }
        if (isDivisible(tools, branch)) {
            stack.push(new Siblings(tools, branch, children(tools, branch)));
            return true;
        }
        return finish(tools, branch);
    }

    /**
     * Chia những nhánh còn lại thành các phần việc, theo đúng thứ tự. Chỉ chia nhỏ những nhánh gần đáy, còn trên ngọn
     * thì gom lại một phần.
     */
    private List<List<Branch>> divide(Deque<Siblings> stack, int parts) {
        List<List<Branch>> pieces = new ArrayList<>();
        List<Branch> top = new ArrayList<>();
        for (Iterator<Siblings> each = stack.descendingIterator(); each.hasNext(); ) {
            Siblings siblings = each.next();
            List<Branch> remaining = siblings.takeRemaining();
            if (pieces.size() < parts && remaining.stream().anyMatch(branch -> isHeavy(siblings.tools, branch))) {
                pieces.addAll(0, cut(remaining, Math.ceilDiv(remaining.size(), parts)));
            } else {
                top.addAll(0, remaining);
            }
        }
        if (!top.isEmpty()) {
            pieces.addFirst(top);
        }
        return pieces;
    }

    private static List<List<Branch>> cut(List<Branch> branches, int size) {
        List<List<Branch>> pieces = new ArrayList<>();
        for (int from = 0; from < branches.size(); from += size) {
            pieces.add(branches.subList(from, Math.min(branches.size(), from + size)));
        }
        return pieces;
    }

    private boolean isHeavy(QueryPipeline tools, Branch branch) {
        return branch.place().part() != null || isDivisible(tools, branch);
    }

    /** Từ đây còn phải đọc thêm nhiều, và biết cách làm từng bước một. */
    private boolean isDivisible(QueryPipeline tools, Branch branch) {
        return switch (clauses.get(branch.clause())) {
            case Clause.Match match
            when !match.optional() ->
                SearchSplitter.needsMoreReads(tools.plan(match), branch.place()) || branch.clause() < lastMatch;
            case Clause.Project _, Clause.Unwind _ -> branch.clause() < lastMatch;
            default -> false;
        };
    }

    /** Làm một bước của nhánh này, đưa ra các nhánh con. */
    private Stream<Branch> children(QueryPipeline tools, Branch branch) {
        int next = branch.clause() + 1;
        return switch (clauses.get(branch.clause())) {
            case Clause.Unwind unwind -> itemsOf(tools, unwind, branch.row()).map(row -> Branch.startOf(next, row));
            case Clause.Project project -> {
                Evaluator evaluator = tools.context().evaluator();
                Projection projection = tools.projection(project);
                Row shaped = projection.shape(evaluator, branch.row());
                yield evaluator.test(projection.where(), shaped)
                        ? Stream.of(Branch.startOf(next, shaped))
                        : Stream.empty();
            }
            case Clause match -> {
                MatchPlan plan = tools.plan(match);
                yield nextPlaces(tools, plan, branch.place())
                        .map(place -> place.at() == plan.steps().size()
                                ? Branch.startOf(next, place.row())
                                : new Branch(branch.clause(), place));
            }
        };
    }

    private static Stream<Row> itemsOf(QueryPipeline tools, Clause.Unwind unwind, Row row) {
        QueryContext context = tools.context();
        return CypherValues.list(context.evaluator().value(unwind.list(), row)).stream()
                .map(item -> {
                    context.data().budget().step();
                    return row.with(unwind.variable(), item);
                });
    }

    /** Phải đọc cả một loại thì chia việc đọc thành nhiều khúc, không thì đi một bước. */
    private Stream<MatchPlace> nextPlaces(QueryPipeline tools, MatchPlan plan, MatchPlace place) {
        if (failedSplits.get() < MOST_FAILED_SPLITS) {
            List<MatchPlace> parts = splitter(tools).splitReading(plan, place, MOST_PARTS);
            if (parts.size() > 1) {
                return parts.stream();
            }
            if (parts.size() == 1) {
                failedSplits.incrementAndGet();
            }
        }
        return splitter(tools).nextPlaces(plan, place);
    }

    /** Nhánh này chỉ còn đi qua một cạnh nữa là không phải đọc gì thêm. */
    private boolean isOnLastEdge(QueryPipeline tools, Branch branch) {
        return branch.clause() == lastMatch
                && clauses.get(lastMatch) instanceof Clause.Match match
                && !match.optional()
                && SearchSplitter.isOnLastEdge(tools.plan(match), branch.place());
    }

    /** Đi nốt cạnh đó. Trả về phần chưa đi nếu đỉnh có quá nhiều cạnh, hoặc null là không cần thêm dòng nào nữa. */
    private List<MatchPlace> followLastEdges(QueryPipeline tools, Branch branch) {
        MatchPlan plan = tools.plan(clauses.get(lastMatch));
        RowConsumer next = tools.entry(clauses.get(lastMatch + 1));
        return splitter(tools).followLastEdges(plan, branch.place(), MOST_BRANCHES, MOST_PARTS, next::row);
    }

    /** Làm nhánh này một mạch tới hết đoạn. Trả về false là không cần thêm dòng nào nữa. */
    boolean finish(QueryPipeline tools, Branch branch) {
        Clause clause = clauses.get(branch.clause());
        if (branch.place().fresh()) {
            return tools.entry(clause).row(branch.row());
        }
        RowConsumer next = tools.entry(clauses.get(branch.clause() + 1));
        return splitter(tools).resume(tools.plan(clause), branch.place(), next::row);
    }

    private static SearchSplitter splitter(QueryPipeline tools) {
        return tools.context().matcher().splitter();
    }

    private static List<Branch> branchesAt(Branch parent, List<MatchPlace> places) {
        return places.stream().map(place -> new Branch(parent.clause(), place)).toList();
    }
}

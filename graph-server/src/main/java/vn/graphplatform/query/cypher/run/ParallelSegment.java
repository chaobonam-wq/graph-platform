package vn.graphplatform.query.cypher.run;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.session.ParallelExecutor;
import vn.graphplatform.query.cypher.check.VariableKind;
import vn.graphplatform.query.cypher.operator.Aggregation;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.RetainedMemory;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Một đoạn của câu mà nhiều luồng cùng làm được: từ lệnh đầu tới WITH hoặc RETURN đầu tiên phải gom các dòng lại một
 * chỗ. Mỗi luồng làm trọn đoạn này với một phần dữ liệu ({@link BranchRunner}), rồi luồng chính ghép kết quả theo đúng
 * thứ tự.
 *
 * <p>Luồng chính chạy {@link #row}, {@link #end}, {@link #work} và {@link #take}. Luồng giúp việc chỉ chạy
 * {@link Helper}.
 */
final class ParallelSegment implements RowConsumer, ParallelExecutor.Lead<List<Branch>, ParallelSegment.PartialResult> {
    /** Trong lúc tổ khác đang làm thì giữ lại nhiều nhất chừng này dòng để lát nữa chia. */
    private static final int MOST_WAITING = 64;
    /**
     * Cứ nhận được chừng này dòng thì gấp đôi cỡ của một phần: ít dòng thì chia nhỏ cho đều, nhiều dòng thì chia to cho
     * đỡ tốn công giao nhận.
     */
    private static final int DOUBLING = 32;

    /**
     * Kết quả của một phần việc.
     *
     * @param groups các nhóm, khi mệnh đề cuối có hàm gộp; không thì null và kết quả là {@code rows}
     * @param held phần này đang chiếm chừng này chỗ ở nơi đếm chung
     */
    record PartialResult(List<Row> rows, Map<Object, Aggregation.Group> groups, long held) {}

    private final QueryPipeline lead;
    private final List<Clause> clauses;
    private final Map<String, VariableKind> scope;
    private final BranchRunner runner;
    private final RowConsumer serial;
    private final RowConsumer tail;
    /** Kết quả đang chờ ghép của các luồng giúp việc. */
    private final AtomicLong held = new AtomicLong();

    private List<Branch> waiting = new ArrayList<>();
    private ParallelExecutor<List<Branch>, PartialResult> parallelExecutor;
    /** Không đáng chia, hoặc không chia được vì tổ khác đang làm: cứ làm thẳng trên luồng chính. */
    private boolean alone;

    private boolean enough;
    private int batchSize = 1;
    private int batches;

    /**
     * @param clauses các mệnh đề của đoạn, từ {@link #startingAt}
     * @param first đoạn này đứng đầu câu
     */
    ParallelSegment(QueryPipeline lead, List<Clause> clauses, Map<String, VariableKind> scope, boolean first) {
        this.lead = lead;
        this.clauses = clauses;
        this.scope = scope;
        this.runner = new BranchRunner(clauses);
        this.serial = lead.entry(clauses.getFirst());
        this.tail = lead.tail(clauses.getLast());
        // Đoạn phải xem hết mọi dòng thì chia việc không bao giờ làm thừa.
        this.alone = !first && !lead.projection(clauses.getLast()).needsEveryRow();
    }

    /** Đoạn bắt đầu từ mệnh đề thứ {@code at}. Rỗng nếu đoạn không bắt đầu ở đó, hoặc không có gì đáng chia. */
    static List<Clause> startingAt(List<Clause> clauses, int at) {
        if (at > 0 && !Projection.gathersRows(clauses.get(at - 1))) {
            return List.of();
        }
        int last = at;
        while (last < clauses.size() && !Projection.gathersRows(clauses.get(last))) {
            last++;
        }
        boolean searching = clauses.subList(at, last).stream()
                .anyMatch(clause -> clause instanceof Clause.Match match && !match.optional());
        return searching && last < clauses.size() ? clauses.subList(at, last + 1) : List.of();
    }

    // ---- Nhận dòng từ phần trước của câu ----

    @Override
    public boolean row(Row row) {
        if (enough) {
            return false;
        }
        enough = !(alone ? serial.row(row) : share(Branch.startOf(0, row)));
        return !enough;
    }

    /** Giao nhánh này cho tổ luồng. Chưa có tổ thì giữ lại, đợi lâu quá thì tự làm. */
    private boolean share(Branch branch) {
        if (parallelExecutor == null) {
            parallelExecutor = lead.hire(Helper::new, this);
        }
        waiting.add(branch);
        if (parallelExecutor != null) {
            return waiting.size() < batchSize || parallelExecutor.give(nextBatch());
        }
        if (waiting.size() < MOST_WAITING) {
            return true;
        }
        alone = true;
        return waiting.stream().allMatch(each -> runner.finish(lead, each));
    }

    private List<Branch> nextBatch() {
        List<Branch> batch = waiting;
        waiting = new ArrayList<>();
        batches++;
        if (batches % DOUBLING == 0 && batchSize < BranchRunner.MOST_BRANCHES) {
            batchSize *= 2;
        }
        return batch;
    }

    @Override
    public void end() {
        // Tổ của đoạn trước đã nghỉ, nên những dòng giữ lại từ lúc đó giờ mới chia được.
        if (!enough && !alone && parallelExecutor == null && !waiting.isEmpty()) {
            parallelExecutor = lead.hire(Helper::new, this);
        }
        if (!enough && parallelExecutor != null) {
            parallelExecutor.finish(waiting.isEmpty() ? List.of() : List.of(waiting));
        }
        if (parallelExecutor != null) {
            lead.dismiss();
        }
        parallelExecutor = null;
        waiting = new ArrayList<>();
        enough = false;
        batchSize = 1;
        batches = 0;
        serial.end();
    }

    // ---- Luồng chính tự làm, và ghép kết quả ----

    @Override
    public boolean work(List<Branch> branches, ParallelExecutor.Desk<List<Branch>> desk) {
        return runner.run(lead, branches, desk);
    }

    @Override
    public boolean take(PartialResult result) {
        held.addAndGet(-result.held);
        if (result.groups != null) {
            ((Aggregation) tail).merge(result.groups);
            return true;
        }
        for (Row row : result.rows) {
            if (!tail.row(row)) {
                return false;
            }
        }
        return true;
    }

    // ---- Luồng giúp việc ----

    /** Đồ nghề của một luồng giúp việc, và những dòng nó đang gom. */
    private final class Helper implements ParallelExecutor.Worker<List<Branch>, PartialResult> {
        private final QueryMemory memory = new QueryMemory(held);
        private final RetainedMemory retainedMemory = new RetainedMemory(memory);
        private final List<Row> rows = new ArrayList<>();
        private final QueryPipeline tools;
        private final RowConsumer last;

        Helper(LimitedGraphSession view) {
            this.tools = lead.forHelper(view, memory, clauses, scope, this::keep);
            this.last = tools.entry(clauses.getLast());
        }

        private boolean keep(Row row) {
            retainedMemory.row(row);
            return rows.add(row);
        }

        @Override
        public PartialResult work(List<Branch> branches, ParallelExecutor.Desk<List<Branch>> desk) {
            try {
                runner.run(tools, branches, desk);
                return handOver();
            } catch (RuntimeException | StackOverflowError e) {
                memory.forget();
                throw e;
            }
        }

        private PartialResult handOver() {
            if (last instanceof Aggregation aggregation) {
                return new PartialResult(List.of(), aggregation.release(), memory.handOver());
            }
            last.end();
            List<Row> all = List.copyOf(rows);
            rows.clear();
            retainedMemory.handOver();
            return new PartialResult(all, null, memory.handOver());
        }
    }
}

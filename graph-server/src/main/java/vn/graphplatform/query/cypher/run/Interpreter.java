package vn.graphplatform.query.cypher.run;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.api.QueryEngine.Output;
import vn.graphplatform.query.cypher.operator.EachRow;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.plan.CountPlan;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.profile.ProfileMeter;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Clause.Mode;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.query.model.QueryPlan;

/**
 * Chạy một câu Cypher đã đọc thành cây.
 *
 * <p>Đường đi khi đọc code: {@link #run} nhờ {@link QueryPipeline} nối các mệnh đề thành một chuỗi, rồi đẩy vào đầu
 * chuỗi đúng một dòng trống. Dòng đó đi qua từng mệnh đề, mỗi mệnh đề thêm biến hoặc sinh thêm dòng, và RETURN đưa kết
 * quả cho {@link Output}.
 */
public final class Interpreter {
    private final QueryContext context;
    private final OperationRecorder operations;
    private final Clause.Statement statement;
    private final Output output;
    private final QueryPipeline pipeline;
    /** Tên các cột trả về, chỉ biết sau khi dựng xong. */
    private final List<String> columns = new ArrayList<>();

    private Interpreter(LimitedGraphSession data, Clause.Statement statement, Output output) {
        ProfileMeter profileMeter = statement.mode() == Mode.PROFILE ? new ProfileMeter(data.budget()) : null;
        this.context = QueryContext.of(data, statement.writes(), profileMeter);
        this.operations =
                statement.mode() == Mode.RUN ? OperationRecorder.off() : OperationRecorder.recording(profileMeter);
        this.statement = statement;
        this.output = output;
        this.pipeline = QueryPipeline.of(context, operations, statement, this::sendRow);
    }

    public static void run(LimitedGraphSession data, Clause.Statement statement, Output output) {
        new Interpreter(data, statement, output).run();
    }

    /** Kiểm tra cả câu mà không chạy mệnh đề nào. */
    public static void verify(LimitedGraphSession data, Clause.Statement statement) {
        QueryContext context = QueryContext.of(data, statement.writes(), null);
        build(QueryPipeline.of(context, OperationRecorder.off(), statement, row -> false), statement);
    }

    private static List<RowConsumer> build(QueryPipeline pipeline, Clause.Statement statement) {
        return pipeline.build(statement, Collections.nCopies(statement.parts().size(), Map.of()));
    }

    private void run() {
        if (statement.writes() && statement.mode() != Mode.EXPLAIN) {
            context.data().editor();
        }
        List<RowConsumer> parts = buildParts();
        if (statement.mode() == Mode.EXPLAIN) {
            explain();
            return;
        }
        boolean returnsNothing = pipeline.returned().isEmpty();
        columns.addAll(
                returnsNothing
                        ? WriteClauses.COUNTS
                        : pipeline.returned().getFirst().keySet());
        output.columns(columns);
        execute(parts);
        if (returnsNothing) {
            output.row(context.writeClauses().counts());
        }
        if (statement.mode() == Mode.PROFILE) {
            output.plan(plan(true));
        }
    }

    private List<RowConsumer> buildParts() {
        List<RowConsumer> parts = build(pipeline, statement);
        return CountPlan.of(context.data().schema(), statement)
                .map(plan -> List.of(count(plan)))
                .orElse(parts);
    }

    private void execute(List<RowConsumer> parts) {
        try {
            for (RowConsumer part : parts) {
                part.row(Row.EMPTY);
                part.end();
            }
        } finally {
            pipeline.dismiss();
        }
    }

    private boolean sendRow(Row row) {
        return output.row(columns.stream()
                .map(name -> context.evaluator().plain(row.get(name)))
                .toList());
    }

    /** Thay cả câu bằng một phép đếm khóa. */
    private RowConsumer count(CountPlan plan) {
        operations.clear();
        PlanOperation operation = operations.add(
                plan.edges() ? Kind.COUNT_EDGES : Kind.COUNT_NODES, String.join(", ", plan.labels()), 1.0);
        return operations.connect(
                operation,
                this::sendRow,
                to -> new EachRow(
                        context.memory(), (row, out) -> out.row(row.with(plan.column(), countNow(plan))), to));
    }

    private long countNow(CountPlan plan) {
        LimitedGraphSession data = context.data();
        return plan.edges() ? data.countEdges(plan.labels()) : data.countVertices(plan.labels());
    }

    // ---- EXPLAIN và PROFILE ----

    private QueryPlan plan(boolean measured) {
        return operations.show(measured, context.matcher().planner().advice());
    }

    /** Đưa ra kế hoạch, và cả dưới dạng bảng để chỗ nào chỉ hiện được bảng cũng xem được. */
    private void explain() {
        QueryPlan plan = plan(false);
        output.plan(plan);
        output.columns(List.of("Bước", "Việc", "Chi tiết", "Ước lượng số dòng"));
        sendSteps(plan.steps(), "");
    }

    private void sendSteps(List<QueryPlan.Step> steps, String before) {
        for (int i = 0; i < steps.size(); i++) {
            QueryPlan.Step step = steps.get(i);
            String number = before + (i + 1);
            output.row(Arrays.asList(number, step.operator() + ": " + step.name(), step.detail(), step.expectedRows()));
            sendSteps(step.inner(), number + ".");
        }
    }
}

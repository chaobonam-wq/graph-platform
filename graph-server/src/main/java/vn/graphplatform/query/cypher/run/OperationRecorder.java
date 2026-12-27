package vn.graphplatform.query.cypher.run;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import vn.graphplatform.query.cypher.operator.RowConsumer;
import vn.graphplatform.query.cypher.profile.PlanOperation;
import vn.graphplatform.query.cypher.profile.PlanOperation.Kind;
import vn.graphplatform.query.cypher.profile.ProfileMeter;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.query.model.QueryPlan;

/**
 * Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE. Người viết không hỏi câu chạy thế nào thì
 * không ghi gì, và mọi hàm ở đây trả về null.
 */
final class OperationRecorder {
    /** Đo từng bước, null khi câu không chạy bằng PROFILE. */
    private final ProfileMeter profileMeter;
    /** Nơi ghi các bước của phần đang dựng, null là không ghi. */
    private List<PlanOperation> operations;

    private OperationRecorder(ProfileMeter profileMeter, List<PlanOperation> operations) {
        this.profileMeter = profileMeter;
        this.operations = operations;
    }

    static OperationRecorder recording(ProfileMeter profileMeter) {
        return new OperationRecorder(profileMeter, new ArrayList<>());
    }

    static OperationRecorder off() {
        return new OperationRecorder(null, null);
    }

    /** Để ghi các bước của câu con vào bên trong bước này. */
    OperationRecorder inside(PlanOperation operation) {
        return new OperationRecorder(profileMeter, operation == null ? null : operation.inner());
    }

    boolean isOn() {
        return operations != null;
    }

    PlanOperation add(Kind kind, String detail, Double expected) {
        if (operations == null) {
            return null;
        }
        PlanOperation operation = new PlanOperation(kind, detail, expected);
        operations.add(operation);
        return operation;
    }

    void addAll(List<PlanOperation> more) {
        operations.addAll(more);
    }

    void clear() {
        if (operations != null) {
            operations.clear();
        }
    }

    /** Dựng một phần mà các bước của nó nằm bên trong {@code operation}. */
    <T> T within(PlanOperation operation, Supplier<T> work) {
        if (operation == null) {
            return work.get();
        }
        List<PlanOperation> outside = operations;
        operations = operation.inner();
        try {
            return work.get();
        } finally {
            operations = outside;
        }
    }

    /** Tới đây có khoảng bao nhiêu dòng. */
    Double expected() {
        return operations == null ? null : PlanOperation.last(operations, 1);
    }

    /** Tới đây có khoảng bao nhiêu dòng, nếu chỉ lấy nhiều nhất chừng này. */
    Double expectedAtMost(long limit) {
        return operations == null ? null : Double.valueOf(Math.min(expected(), limit));
    }

    /** Một điều kiện lọc thì coi như bỏ đi một nửa. */
    Double expectedAfterFilter() {
        return operations == null ? null : Double.valueOf(expected() / 2);
    }

    /** Nối một bước vào trước {@code next}. Đang đo thì bọc thêm một lớp ở hai đầu, để tính công cho đúng bước. */
    RowConsumer connect(PlanOperation operation, RowConsumer next, UnaryOperator<RowConsumer> build) {
        if (profileMeter == null) {
            return build.apply(next);
        }
        return new MeasuredStep(operation, build.apply(new CountedRows(operation, next)));
    }

    QueryPlan show(boolean measured, List<QueryPlan.Advice> advice) {
        List<QueryPlan.Step> steps =
                operations.stream().map(operation -> operation.show(measured)).toList();
        return new QueryPlan(measured, steps, advice);
    }

    /** Đếm những dòng mà một bước đưa ra. */
    private record CountedRows(PlanOperation operation, RowConsumer next) implements RowConsumer {
        @Override
        public boolean row(Row row) {
            operation.out();
            return next.row(row);
        }

        @Override
        public void end() {
            next.end();
        }
    }

    /** Tính thời gian và số lần đọc cho bước này trong lúc nó làm. */
    private final class MeasuredStep implements RowConsumer {
        private final PlanOperation operation;
        private final RowConsumer step;

        MeasuredStep(PlanOperation operation, RowConsumer step) {
            this.operation = operation;
            this.step = step;
        }

        @Override
        public boolean row(Row row) {
            return profileMeter.in(operation, () -> step.row(row));
        }

        @Override
        public void end() {
            profileMeter.in(operation, () -> {
                step.end();
                return true;
            });
        }
    }
}

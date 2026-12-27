package vn.graphplatform.query.cypher.profile;

import java.util.function.BooleanSupplier;
import vn.graphplatform.execution.session.ExecutionBudget;

/**
 * Đo từng bước khi câu chạy bằng PROFILE. Các bước gọi lồng vào nhau, nên mỗi lần chuyển bước là một lần chốt số lần
 * đọc và thời gian cho bước đang làm: tổng của các bước luôn bằng số của cả câu.
 */
public final class ProfileMeter {
    private final ExecutionBudget executionBudget;
    private PlanOperation now;
    private long reads;
    private long time = System.nanoTime();

    public ProfileMeter(ExecutionBudget executionBudget) {
        this.executionBudget = executionBudget;
    }

    /** Làm một việc và tính công cho {@code operation}, trừ những đoạn mà nó gọi sang bước khác. */
    public boolean in(PlanOperation planOperation, BooleanSupplier work) {
        PlanOperation before = change(planOperation);
        try {
            return work.getAsBoolean();
        } finally {
            change(before);
        }
    }

    /** Bước đang làm. */
    public PlanOperation now() {
        return now;
    }

    private PlanOperation change(PlanOperation next) {
        long readsNow = executionBudget.reads();
        long timeNow = System.nanoTime();
        if (now != null) {
            now.spent(readsNow - reads, timeNow - time);
        }
        reads = readsNow;
        time = timeNow;
        PlanOperation before = now;
        now = next;
        return before;
    }
}

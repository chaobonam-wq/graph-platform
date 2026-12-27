package vn.graphplatform.query.api;

import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.task.model.Task;

/** Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử. */
public interface QueryJournal {
    /** Nơi việc đang chạy cho biết nó đã đọc bao nhiêu. Xem lại được cả khi việc đó hỏng giữa chừng. */
    final class Cost {
        private volatile LongSupplier reads = () -> 0;

        public void of(LimitedGraphSession view) {
            reads = view.budget()::reads;
        }

        public long reads() {
            return reads.getAsLong();
        }
    }

    /** Làm {@code work} rồi ghi lại là được hay không được, mất bao lâu và đọc bao nhiêu. */
    <T> T record(Graph graph, Language language, String content, Function<Cost, T> work);

    /**
     * Gửi một tác vụ và ghi lại nó.
     *
     * @param input dữ liệu vào của tác vụ, tính từ số hiệu của dòng vừa ghi, để tác vụ biết phải báo kết quả vào đâu
     */
    Task submit(Graph graph, Language language, String content, String type, String name, LongFunction<Object> input);

    /** Tác vụ gọi hàm này để làm việc của mình và báo kết quả vào dòng đã ghi lúc gửi. */
    <T> T finish(long id, Function<Cost, T> work);

    /** Tác vụ dừng vì lý do không lường trước. Đã ghi lý do rồi thì giữ nguyên. */
    void failed(long id);
}

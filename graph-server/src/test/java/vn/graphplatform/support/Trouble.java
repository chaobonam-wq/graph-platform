package vn.graphplatform.support;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Tạo ra những lúc trớ trêu mà chạy bình thường hiếm khi gặp: hai người làm cùng lúc, máy chủ sập giữa chừng. */
@Component
public class Trouble {
    /** Đủ để việc kia đọc xong những gì nó đọc trước khi giữ dòng. */
    private static final long HEAD_START = 500;

    private final TransactionTemplate transaction;
    private volatile boolean crash;

    Trouble(PlatformTransactionManager transactions) {
        this.transaction = new TransactionTemplate(transactions);
    }

    /** Một người đã đổi dữ liệu nhưng chưa lưu xong thì việc kia bắt đầu. Trả về kết quả của việc kia. */
    public <T> T meanwhile(Runnable change, Callable<T> other) throws Exception {
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            Future<T> answer = transaction.execute(_ -> {
                change.run();
                Future<T> started = thread.submit(other);
                try {
                    Thread.sleep(HEAD_START);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                return started;
            });
            return answer.get();
        }
    }

    /** Lần gửi tác vụ kế tiếp hỏng, như khi máy chủ sập giữa chừng. */
    public void crashNextTask() {
        crash = true;
    }

    @EventListener
    void onEvent(PayloadApplicationEvent<?> event) {
        if (!crash || !event.getPayload().getClass().getSimpleName().equals("TaskSubmitted")) {
            return;
        }
        crash = false;
        throw new IllegalStateException("Máy chủ sập");
    }
}

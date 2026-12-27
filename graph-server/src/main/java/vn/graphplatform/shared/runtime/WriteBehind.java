package vn.graphplatform.shared.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.TransactionException;

/**
 * Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải
 * chờ ổ đĩa cho từng dòng. Lúc rảnh thì dòng nào tới là ghi ngay; lúc bận thì trong khi ghi lô này, lô sau tự dày lên.
 *
 * <p>Đổi lại, máy tắt đột ngột thì mất vài dòng cuối chưa kịp ghi. Vì vậy chỉ dùng cho thứ thiếu vài dòng cũng không
 * làm sai dữ liệu.
 */
public final class WriteBehind<T> implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(WriteBehind.class);
    private static final int MOST_WAITING = 10_000;
    private static final int LARGEST_BATCH = 500;

    private final String name;
    private final Consumer<List<T>> write;
    private final BlockingQueue<T> waiting = new LinkedBlockingQueue<>(MOST_WAITING);
    private final Semaphore arrived = new Semaphore(0);
    /** Công bằng, để người chờ đọc không bị luồng ghi giành lượt mãi. */
    private final ReentrantLock writing = new ReentrantLock(true);

    private volatile boolean closed;

    /** @param write ghi cả lô hoặc không ghi gì, tức là phải nằm trong một giao dịch */
    public WriteBehind(String name, Consumer<List<T>> write) {
        this.name = name;
        this.write = write;
        Thread.ofVirtual().name("ghi " + name).start(this::keepWriting);
    }

    public void add(T row) {
        // Ghi không kịp thì người gửi phải ghi giúp, để hàng chờ không phình mãi.
        while (!waiting.offer(row)) {
            flush();
        }
        if (closed) {
            flush();
        } else {
            arrived.release();
        }
    }

    /**
     * Bỏ những dòng đang chờ mà không ghi nữa, khi thứ chúng nói tới sắp bị xóa. Không chờ lô đang ghi dở: người gọi
     * thường đang giữ khóa trong SQL, mà lô đó lại có thể đang chờ đúng khóa ấy.
     */
    public void forget(Predicate<T> unwanted) {
        waiting.removeIf(unwanted);
    }

    /** Ghi hết những dòng đang chờ. Ai sắp đọc nơi đó thì gọi trước, để luôn thấy dòng vừa thêm. */
    public void flush() {
        writing.lock();
        try {
            // Chỉ lấy những dòng có từ trước, không thì lúc bận sẽ không bao giờ dừng.
            for (int left = waiting.size(); left > 0; left -= LARGEST_BATCH) {
                List<T> batch = new ArrayList<>();
                waiting.drainTo(batch, Math.min(left, LARGEST_BATCH));
                save(batch);
            }
        } finally {
            writing.unlock();
        }
    }

    /** Một dòng hỏng thì không được kéo theo cả lô: chia đôi dần cho tới khi chỉ còn đúng dòng đó. */
    private void save(List<T> batch) {
        try {
            write.accept(batch);
        } catch (TransactionException e) {
            // Cơ sở dữ liệu không trả lời. Chia nhỏ thì mỗi phần lại chờ hết giờ thêm một lần nữa.
            LOG.error("Mất {} dòng của {} vì không mở được giao dịch", batch.size(), name, e);
        } catch (RuntimeException e) {
            if (batch.size() == 1) {
                LOG.error("Không ghi được một dòng vào {}", name, e);
                return;
            }
            save(batch.subList(0, batch.size() / 2));
            save(batch.subList(batch.size() / 2, batch.size()));
        }
    }

    private void keepWriting() {
        while (!closed) {
            arrived.acquireUninterruptibly();
            arrived.drainPermits();
            flush();
        }
    }

    /** Ghi nốt rồi nghỉ. Không ngắt luồng đang ghi, vì H2 đóng cả file dữ liệu khi luồng đang ghi bị ngắt. */
    @Override
    public void close() {
        closed = true;
        arrived.release();
        flush();
    }
}

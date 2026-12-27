package vn.graphplatform.operations.monitor.application;

import com.sun.management.GarbageCollectionNotificationInfo;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;
import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. Bộ nhớ đang dùng lúc nào cũng gồm
 * cả rác chưa dọn, nên phải xem phần còn lại ngay sau mỗi lần Java dọn rác. Mà lần dọn nhanh thì bỏ sót nhiều, nên
 * trước khi từ chối phải dọn kỹ một lần rồi xem lại.
 */
@Component
public class MemoryGuard {
    /** Dọn kỹ làm mọi việc khựng lại, nên không được làm dồn dập. */
    private static final long CLEAN_EVERY = TimeUnit.SECONDS.toNanos(30);

    private final double limit;
    private final DoubleSupplier cleaning;
    private final Set<String> heap = ManagementFactory.getMemoryPoolMXBeans().stream()
            .filter(pool -> pool.getType() == MemoryType.HEAP)
            .map(MemoryPoolMXBean::getName)
            .collect(Collectors.toSet());
    private final NotificationListener listener = this::onCollected;
    private final AtomicLong cleaned = new AtomicLong(System.nanoTime() - CLEAN_EVERY);
    private volatile double kept;

    /** @param limit phần bộ nhớ, từ 0 đến 1, mà quá đó thì từ chối */
    @Autowired
    MemoryGuard(@Value("${graph.memory.limit:0.9}") double limit) {
        this(limit, MemoryGuard::clean);
    }

    /** @param cleaning dọn kỹ, rồi trả về phần bộ nhớ vẫn bị giữ */
    MemoryGuard(double limit, DoubleSupplier cleaning) {
        this.limit = limit;
        this.cleaning = cleaning;
    }

    private static double clean() {
        System.gc();
        return (double) ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()
                / Runtime.getRuntime().maxMemory();
    }

    @PostConstruct
    void listen() {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector instanceof NotificationEmitter emitter) {
                emitter.addNotificationListener(listener, null, null);
            }
        }
    }

    @PreDestroy
    void stopListening() throws Exception {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector instanceof NotificationEmitter emitter) {
                emitter.removeNotificationListener(listener);
            }
        }
    }

    private void onCollected(Notification notification, Object nothing) {
        if (!notification.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) {
            return;
        }
        long left = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData())
                .getGcInfo()
                .getMemoryUsageAfterGc()
                .entrySet()
                .stream()
                .filter(pool -> heap.contains(pool.getKey()))
                .mapToLong(pool -> pool.getValue().getUsed())
                .sum();
        collected((double) left / Runtime.getRuntime().maxMemory());
    }

    /** @param kept phần bộ nhớ vẫn bị giữ sau khi dọn rác */
    public void collected(double kept) {
        this.kept = kept;
    }

    public double kept() {
        return kept;
    }

    /** Bộ nhớ đã quá mức cho phép chưa. Gần tới mức thì dọn rác kỹ một lần rồi mới trả lời. */
    public boolean isFull() {
        if (kept <= limit) {
            return false;
        }
        long last = cleaned.get();
        long now = System.nanoTime();
        if (now - last >= CLEAN_EVERY && cleaned.compareAndSet(last, now)) {
            collected(cleaning.getAsDouble());
        }
        return kept > limit;
    }
}

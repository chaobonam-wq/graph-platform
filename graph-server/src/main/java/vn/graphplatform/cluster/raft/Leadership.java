package vn.graphplatform.cluster.raft;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.event.LeadershipLost;
import vn.graphplatform.cluster.event.LeadershipTaken;

/**
 * Canh xem máy này có được bầu làm máy chính không. Được bầu thì phải làm đủ các bước nhận vai rồi mới nhận yêu cầu;
 * thôi vai thì dừng mọi việc đang chạy. Mọi bước chạy trên một luồng duy nhất nên không bao giờ vừa nhận vừa thôi.
 */
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class Leadership implements DisposableBean {
    private static final Logger LOG = LoggerFactory.getLogger(Leadership.class);
    private static final long LOOK_MS = 100;
    private static final long RETRY_MS = 1_000;
    /** Nhận vai hỏng chừng này lần liền thì để máy khác thử. */
    private static final int GIVE_UP_AFTER = 5;

    private static final long SYNC_BYTES = 256L << 20;
    private static final long SYNC_EVERY = TimeUnit.MINUTES.toNanos(10);

    private final RaftNode node;
    private final RaftCluster cluster;
    private final SqlFence sql;
    private final ApplicationEventPublisher events;
    private final AtomicBoolean syncing = new AtomicBoolean();
    private volatile boolean stopping;
    private Thread watcher;
    /** Đang giữ vai ở nhiệm kỳ nào, 0 là không giữ. */
    private volatile long term;

    private int failures;
    private String leader;
    private long lastSync = System.nanoTime();

    Leadership(RaftNode node, RaftCluster cluster, SqlFence sql, ApplicationEventPublisher events) {
        this.node = node;
        this.cluster = cluster;
        this.sql = sql;
        this.events = events;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() throws IOException {
        node.start();
        watcher = Thread.ofPlatform().name("leadership").start(this::watch);
    }

    private void watch() {
        while (!stopping) {
            try {
                look();
                Thread.sleep(LOOK_MS);
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                LOG.error("Lỗi khi canh vai máy chính", e);
                pause();
            }
        }
    }

    private void look() {
        boolean elected = node.elected();
        long now = node.term();
        // Mất vai rồi được bầu lại ngay thì cũng phải nhận vai từ đầu, vì giữa hai lần có thể đã có máy khác làm máy
        // chính.
        if (term != 0 && (!elected || now != term || !node.leading())) {
            stepDown();
        }
        if (elected && term == 0) {
            takeOver(now);
        }

        String address = node.leaderAddress();
        if (address != null && !address.equals(leader)) {
            leader = address;
            events.publishEvent(new LeaderChanged(address));
        }
        syncSometimes();
    }

    private void takeOver(long now) {
        long start = System.nanoTime();
        try {
            sql.takeOver(node::confirm);
            long sqlDone = System.nanoTime();
            node.allowWrites(true);
            events.publishEvent(new LeadershipTaken(node.latest()));
            node.announceStores();
            node.serve(true);
            term = now;
            failures = 0;
            LOG.info(
                    "Máy này bắt đầu làm máy chính, nhiệm kỳ {}. Nhận vai hết {} "
                            + "ms, trong đó {} ms giành quyền ghi SQL",
                    now,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                    TimeUnit.NANOSECONDS.toMillis(sqlDone - start));
        } catch (RuntimeException e) {
            stepDown();
            if (stopping) {
                return;
            }
            LOG.error("Được bầu làm máy chính nhưng chưa nhận vai được, sẽ thử lại", e);
            if (++failures >= GIVE_UP_AFTER) {
                failures = 0;
                cluster.giveUp();
            }
            pause();
        }
    }

    private void stepDown() {
        node.serve(false);
        node.allowWrites(false);
        term = 0;
        events.publishEvent(new LeadershipLost());
        LOG.info("Máy này không còn là máy chính");
    }

    /** Đẩy các kho xuống ổ đĩa mất một lúc, nên làm ở luồng khác. */
    private void syncSometimes() {
        long bytes = node.unsynced();
        if (bytes == 0
                || bytes < SYNC_BYTES && System.nanoTime() - lastSync < SYNC_EVERY
                || !syncing.compareAndSet(false, true)) {
            return;
        }
        lastSync = System.nanoTime();
        Thread.ofVirtual().start(() -> {
            try {
                node.sync();
            } catch (RuntimeException e) {
                if (!stopping) {
                    LOG.warn("Chưa đẩy được dữ liệu xuống ổ đĩa, lát nữa thử lại", e);
                }
            } finally {
                syncing.set(false);
            }
        });
    }

    private void pause() {
        try {
            Thread.sleep(RETRY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Tắt có chủ ý thì nhường vai trước, để máy khác thay ngay chứ không phải chờ hết giờ mới bầu. */
    @Override
    public void destroy() throws InterruptedException {
        stopping = true;
        if (watcher == null) {
            return;
        }
        watcher.join();
        if (term == 0) {
            return;
        }
        stepDown();
        try {
            cluster.giveUp();
        } catch (RuntimeException e) {
            LOG.warn("Chưa nhường được vai máy chính, các máy khác sẽ tự bầu", e);
        }
    }
}

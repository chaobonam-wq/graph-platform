package vn.graphplatform.cluster.raft;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

/**
 * Trong cụm thì những việc {@code @Scheduled} chỉ chạy ở máy chính. Máy khác tới giờ cũng bỏ qua, vì không được ghi gì.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class LeaderOnlySchedules {
    @Bean
    TaskScheduler taskScheduler(RaftNode node) {
        Scheduler scheduler = new Scheduler(node);
        scheduler.setVirtualThreads(true);
        scheduler.setThreadNamePrefix("scheduling-");
        return scheduler;
    }

    private static final class Scheduler extends SimpleAsyncTaskScheduler {
        private final transient RaftNode node;

        Scheduler(RaftNode node) {
            this.node = node;
        }

        private Runnable onlyLeading(Runnable task) {
            return () -> {
                if (node.leading()) {
                    task.run();
                }
            };
        }

        @Override
        public ScheduledFuture<?> schedule(Runnable task, Trigger trigger) {
            return super.schedule(onlyLeading(task), trigger);
        }

        @Override
        public ScheduledFuture<?> schedule(Runnable task, Instant start) {
            return super.schedule(onlyLeading(task), start);
        }

        @Override
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Instant start, Duration period) {
            return super.scheduleAtFixedRate(onlyLeading(task), start, period);
        }

        @Override
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Duration period) {
            return super.scheduleAtFixedRate(onlyLeading(task), period);
        }

        @Override
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Instant start, Duration delay) {
            return super.scheduleWithFixedDelay(onlyLeading(task), start, delay);
        }

        @Override
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Duration delay) {
            return super.scheduleWithFixedDelay(onlyLeading(task), delay);
        }
    }
}

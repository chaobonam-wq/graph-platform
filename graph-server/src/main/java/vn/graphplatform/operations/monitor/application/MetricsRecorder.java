package vn.graphplatform.operations.monitor.application;

import com.sun.management.OperatingSystemMXBean;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.api.RunningWork;

/** Cứ mười giây ghi lại tình hình máy chủ một lần, nhớ một giờ gần nhất. Muốn xem lâu hơn thì dùng Prometheus. */
@Component
public class MetricsRecorder {
    private static final int REMEMBERED = 360;

    /**
     * Tình hình ở một thời điểm.
     *
     * @param cpu phần CPU của cả máy mà máy chủ này dùng, từ 0 đến 1
     * @param heap bộ nhớ Java đang dùng, tính cả rác chưa dọn
     * @param requests số yêu cầu mỗi giây, tính từ lần ghi trước
     * @param milliseconds thời gian trả lời trung bình
     * @param errors số yêu cầu mà máy chủ bị lỗi (mã 5xx), tính từ lần ghi trước
     */
    record Sample(
            LocalDateTime time,
            double cpu,
            long heap,
            double requests,
            double milliseconds,
            long errors,
            int running) {}

    /** Các bộ đếm chỉ có tăng, nên phải nhớ lần đọc trước để biết khoảng vừa rồi có bao nhiêu. */
    private record Total(long nanos, long requests, double milliseconds, long errors) {}

    private final MeterRegistry meters;
    private final RunningWork running;
    private final OperatingSystemMXBean system = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
    private final Deque<Sample> samples = new ArrayDeque<>();
    private Total before;

    MetricsRecorder(MeterRegistry meters, RunningWork running) {
        this.meters = meters;
        this.running = running;
        this.before = total();
    }

    @Scheduled(fixedRateString = "10s")
    public synchronized void record() {
        Total now = total();
        long requests = now.requests - before.requests;
        double seconds = Math.max(1, now.nanos - before.nanos) / 1e9;
        Runtime java = Runtime.getRuntime();
        samples.addLast(new Sample(
                LocalDateTime.now(),
                Math.max(0, system.getProcessCpuLoad()),
                java.totalMemory() - java.freeMemory(),
                requests / seconds,
                requests == 0 ? 0 : (now.milliseconds - before.milliseconds) / requests,
                now.errors - before.errors,
                running.list().size()));
        if (samples.size() > REMEMBERED) {
            samples.removeFirst();
        }
        before = now;
    }

    synchronized List<Sample> samples() {
        return List.copyOf(samples);
    }

    private Total total() {
        Collection<Timer> timers = meters.find("http.server.requests").timers();
        return new Total(
                System.nanoTime(),
                timers.stream().mapToLong(Timer::count).sum(),
                timers.stream()
                        .mapToDouble(timer -> timer.totalTime(TimeUnit.MILLISECONDS))
                        .sum(),
                timers.stream()
                        .filter(timer -> "SERVER_ERROR".equals(timer.getId().getTag("outcome")))
                        .mapToLong(Timer::count)
                        .sum());
    }
}

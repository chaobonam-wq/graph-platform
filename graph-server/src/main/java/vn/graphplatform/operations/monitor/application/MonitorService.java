package vn.graphplatform.operations.monitor.application;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.execution.api.RunningWork;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/** Máy chủ khỏe hay yếu: bộ nhớ, ổ đĩa, cơ sở dữ liệu, và đang bận tới đâu. */
@Service
public class MonitorService {
    private final MetricsRecorder metricsRecorder;
    private final MemoryGuard memory;
    private final RunningWork running;
    private final GraphCatalog graphs;
    private final GraphStores stores;
    private final BackgroundTasks tasks;
    private final DatabaseHealth database;

    MonitorService(
            MetricsRecorder metricsRecorder,
            MemoryGuard memory,
            RunningWork running,
            GraphCatalog graphs,
            GraphStores stores,
            BackgroundTasks tasks,
            DatabaseHealth database) {
        this.metricsRecorder = metricsRecorder;
        this.memory = memory;
        this.running = running;
        this.graphs = graphs;
        this.stores = stores;
        this.tasks = tasks;
        this.database = database;
    }

    /**
     * @param uptime mili giây từ lúc bật máy chủ
     * @param heapKept phần bộ nhớ vẫn bị giữ sau khi dọn rác
     * @param tasks số tác vụ theo trạng thái trong một ngày qua
     */
    record Overview(
            String java,
            int processors,
            long uptime,
            long heap,
            long heapMax,
            double heapKept,
            GraphStores.Disk disk,
            DatabaseHealth.Health database,
            int graphs,
            Map<Task.Status, Long> tasks,
            int running,
            List<MetricsRecorder.Sample> samples) {}

    public Overview overview() {
        Runtime java = Runtime.getRuntime();
        return new Overview(
                Runtime.version().toString(),
                java.availableProcessors(),
                ManagementFactory.getRuntimeMXBean().getUptime(),
                java.totalMemory() - java.freeMemory(),
                java.maxMemory(),
                memory.kept(),
                stores.disk(),
                database.check(),
                graphs.all().size(),
                tasks.count(yesterday()),
                running.list().size(),
                metricsRecorder.samples());
    }

    static LocalDateTime yesterday() {
        return LocalDateTime.now().minusDays(1);
    }
}

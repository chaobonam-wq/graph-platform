package vn.graphplatform.execution.runtime;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.api.RunningWork;
import vn.graphplatform.execution.session.ExecutionBudget;

/** Những câu truy vấn và thuật toán đang chạy, để quản trị xem và dừng khi cần. */
@Component
public class RunningWorkRegistry implements RunningWork {
    private static final int LONGEST = 500;

    /** Một câu đang chạy; đóng lại khi câu xong. */
    final class Entry implements AutoCloseable {
        private final long id = numbers.incrementAndGet();
        private final String username = CurrentUser.name();
        private final LocalDateTime start = LocalDateTime.now();
        private final Graph graph;
        private final String content;
        private final boolean background;
        private final ExecutionBudget executionBudget;
        private final TimeoutInterrupter timeoutInterrupter;

        private Entry(
                Graph graph,
                String content,
                boolean background,
                ExecutionBudget executionBudget,
                TimeoutInterrupter timeoutInterrupter) {
            this.graph = graph;
            this.content = content.length() <= LONGEST ? content : content.substring(0, LONGEST) + "…";
            this.background = background;
            this.executionBudget = executionBudget;
            this.timeoutInterrupter = timeoutInterrupter;
        }

        private Running view() {
            return new Running(
                    id,
                    username,
                    graph.space(),
                    graph.name(),
                    content,
                    background,
                    start,
                    Duration.between(start, LocalDateTime.now()).toMillis(),
                    executionBudget.reads());
        }

        @Override
        public void close() {
            entries.remove(id);
        }
    }

    private final AtomicLong numbers = new AtomicLong();
    private final Map<Long, Entry> entries = new ConcurrentHashMap<>();

    Entry add(
            Graph graph,
            String content,
            boolean background,
            ExecutionBudget executionBudget,
            TimeoutInterrupter timeoutInterrupter) {
        Entry entry = new Entry(graph, content, background, executionBudget, timeoutInterrupter);
        entries.put(entry.id, entry);
        return entry;
    }

    @Override
    public List<Running> list() {
        return entries.values().stream()
                .map(Entry::view)
                .sorted(Comparator.comparing(Running::startedAt))
                .toList();
    }

    @Override
    public void stop(long id) {
        Entry entry = entries.get(id);
        if (entry == null) {
            throw missing("Câu này đã chạy xong");
        }
        entry.executionBudget.stop();
        entry.timeoutInterrupter.ring();
    }
}

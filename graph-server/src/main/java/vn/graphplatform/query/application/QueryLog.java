package vn.graphplatform.query.application;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.LongFunction;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.api.QueryJournal;
import vn.graphplatform.query.api.QueryStatistics;
import vn.graphplatform.query.domain.QueryHistory;
import vn.graphplatform.query.domain.QueryHistory.Status;
import vn.graphplatform.query.domain.QueryShape;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.persistence.QueryHistoryRepository;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.runtime.WriteBehind;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/** Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại. */
@Component
public class QueryLog implements QueryJournal, QueryStatistics {
    /** Số lần chạy gần nhất mà mỗi người xem lại được trên mỗi đồ thị. */
    private static final int KEEP = 500;
    /** Tìm dòng cũ để xóa phải đọc cả {@value #KEEP} dòng, nên đợi có thêm chừng này dòng mới rồi mới dọn một lần. */
    private static final int TRIM_AFTER = 100;

    private record Owner(long graph, String username) {}

    private final QueryHistoryRepository history;
    private final BackgroundTasks tasks;
    private final TransactionTemplate transaction;
    private final WriteBehind<QueryHistory> done;
    /** Những ai có thêm dòng từ lần dọn trước. Chỉ dùng trong {@link #save}, mà mỗi lúc chỉ có một luồng ghi. */
    private final Set<Owner> grown = new HashSet<>();

    private int added;

    QueryLog(QueryHistoryRepository history, BackgroundTasks tasks, TransactionTemplate transaction) {
        this.history = history;
        this.tasks = tasks;
        this.transaction = transaction;
        this.done = new WriteBehind<>("lịch sử truy vấn", this::save);
    }

    @PreDestroy
    void stop() {
        done.close();
    }

    private void save(List<QueryHistory> entries) {
        entries.forEach(entry -> grown.add(new Owner(entry.graphId(), entry.username())));
        boolean enough = added + entries.size() >= TRIM_AFTER;
        transaction.executeWithoutResult(status -> {
            history.saveAll(entries);
            if (enough) {
                grown.forEach(this::trim);
            }
        });
        added += entries.size();
        if (!enough) {
            return;
        }
        grown.clear();
        added = 0;
    }

    private void trim(Owner owner) {
        history.trim(owner.graph(), owner.username(), KEEP);
    }

    @Override
    public <T> T record(Graph graph, Language language, String content, Function<Cost, T> work) {
        LocalDateTime start = LocalDateTime.now();
        Cost cost = new Cost();
        String error = "Máy chủ gặp lỗi";
        try {
            T result = work.apply(cost);
            error = null;
            return result;
        } catch (DomainException e) {
            error = e.getMessage();
            throw e;
        } finally {
            done.add(new QueryHistory(
                    null,
                    graph.id(),
                    CurrentUser.name(),
                    language,
                    content,
                    error == null ? Status.SUCCESS : Status.FAILED,
                    since(start),
                    cost.reads(),
                    QueryShape.of(language, content),
                    error,
                    null,
                    start));
        }
    }

    @Transactional
    @Override
    public Task submit(
            Graph graph, Language language, String content, String type, String name, LongFunction<Object> input) {
        QueryHistory entry = history.save(new QueryHistory(
                null,
                graph.id(),
                CurrentUser.name(),
                language,
                content,
                Status.RUNNING,
                0,
                0,
                QueryShape.of(language, content),
                null,
                null,
                LocalDateTime.now()));
        Task task = tasks.submit(graph, type, name, input.apply(entry.id()));
        history.save(new QueryHistory(
                entry.id(),
                entry.graphId(),
                entry.username(),
                language,
                content,
                entry.status(),
                0,
                0,
                entry.shape(),
                null,
                task.id(),
                entry.createdAt()));
        trim(new Owner(graph.id(), entry.username()));
        return task;
    }

    @Override
    public <T> T finish(long id, Function<Cost, T> work) {
        LocalDateTime start = LocalDateTime.now();
        Cost cost = new Cost();
        try {
            T result = work.apply(cost);
            history.finish(id, Status.SUCCESS, since(start), cost.reads(), null);
            return result;
        } catch (DomainException e) {
            history.finish(id, Status.FAILED, since(start), cost.reads(), e.getMessage());
            throw e;
        }
    }

    @Override
    public void failed(long id) {
        history.findById(id)
                .filter(entry -> entry.status() != Status.FAILED)
                .ifPresent(entry -> history.finish(
                        id, Status.FAILED, since(entry.createdAt()), entry.reads(), "Tác vụ không chạy xong"));
    }

    @Override
    public List<Usage> costliest(LocalDateTime since, int limit) {
        done.flush();
        return history.costliest(since, limit);
    }

    /** {@value #KEEP} lần chạy gần nhất của người hiện tại, mới nhất đứng trước, gồm cả câu vừa chạy xong. */
    public Page<QueryHistory> page(Graph graph, Language language, Paging paging) {
        done.flush();
        String username = CurrentUser.name();
        long total = Math.min(KEEP, history.countByGraphIdAndUsernameAndLanguage(graph.id(), username, language));
        long left = Math.max(0, total - paging.offset());
        List<QueryHistory> page = history.page(
                graph.id(), username, language, paging.all() ? left : Math.min(left, paging.size()), paging.offset());
        return Page.of(page, total, paging);
    }

    public void deleteOf(String username) {
        done.forget(entry -> entry.username().equals(username));
        history.deleteByUsername(username);
    }

    public void deleteOf(Graph graph) {
        done.forget(entry -> entry.graphId() == graph.id());
        history.deleteByGraph(graph.id());
    }

    private static long since(LocalDateTime start) {
        return Duration.between(start, LocalDateTime.now()).toMillis();
    }
}

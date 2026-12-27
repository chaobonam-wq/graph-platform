package vn.graphplatform.task.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.task.model.Task.Status;

@AppTest
@Import(TaskTest.Handlers.class)
class TaskTest {
    private static final Semaphore GATE = new Semaphore(0);
    private static final AtomicInteger NOW = new AtomicInteger();
    private static final AtomicInteger MOST = new AtomicInteger();
    private static final List<Integer> ORDER = Collections.synchronizedList(new ArrayList<>());

    @TestConfiguration(proxyBeanMethods = false)
    static class Handlers {
        /** Chạy cho tới khi được mở cổng. */
        @Bean
        TaskHandler waiting() {
            return handler("waiting", run -> {
                MOST.accumulateAndGet(NOW.incrementAndGet(), Math::max);
                try {
                    while (!GATE.tryAcquire()) {
                        run.progress(50);
                        Thread.sleep(5);
                    }
                    ORDER.add(run.input(Integer.class));
                    return "xong " + run.input(Integer.class);
                } finally {
                    NOW.decrementAndGet();
                }
            });
        }

        @Bean
        TaskHandler broken() {
            return handler("broken", run -> {
                if (run.input(Integer.class) == 1) {
                    throw new IllegalStateException("mật khẩu là 123");
                }
                throw DomainException.bad("Thiếu đỉnh nguồn");
            });
        }

        private interface Work {
            Object run(TaskRun run) throws Exception;
        }

        private static TaskHandler handler(String type, Work work) {
            return new TaskHandler() {
                @Override
                public String type() {
                    return type;
                }

                @Override
                public Object run(TaskRun run) throws Exception {
                    return work.run(run);
                }
            };
        }
    }

    @Autowired
    TaskService tasks;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    ConfigurableApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    private Graph graph() {
        return lifecycle.create(
                "DEFAULT", "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
    }

    private static void await(BooleanSupplier done) {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!done.getAsBoolean()) {
            assertThat(System.nanoTime()).as("chờ quá lâu").isLessThan(deadline);
            Thread.onSpinWait();
        }
    }

    private Status status(Graph graph, Task task) {
        return tasks.get(graph, task.id()).status();
    }

    @Test
    @DisplayName("TSK-1, TSK-2, TSK-4, TSK-5, TSK-6: chỉ chạy sau khi giao dịch xong, tối đa 4 việc cùng lúc, hủy được")
    void queue() {
        Graph graph = graph();
        List<Task> sent = transaction.execute(status -> {
            List<Task> all = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                all.add(tasks.submit(graph, "waiting", "việc " + i, i));
            }
            sleep(300);
            assertThat(NOW.get()).isZero();
            return all;
        });
        await(() -> NOW.get() == 4);
        tasks.cancel(graph, sent.get(0).id());
        tasks.cancel(graph, sent.get(6).id());
        await(() -> NOW.get() == 4 && status(graph, sent.get(4)) == Status.RUNNING);
        GATE.release(5);
        for (Task task : sent.subList(1, 6)) {
            await(() -> status(graph, task) == Status.SUCCESS);
        }
        assertThat(MOST.get()).isEqualTo(4);
        assertThat(status(graph, sent.get(0))).isEqualTo(Status.CANCELLED);
        assertThat(status(graph, sent.get(6))).isEqualTo(Status.CANCELLED);
        assertThat(tasks.get(graph, sent.get(1).id()).result()).isEqualTo("\"xong 1\"");
        assertThat(tasks.get(graph, sent.get(1).id()).progress()).isEqualTo(100);
        assertThatThrownBy(() -> tasks.cancel(graph, sent.get(1).id())).hasMessageContaining("đã kết thúc");

        transaction.executeWithoutResult(status -> {
            tasks.submit(graph, "waiting", "bị hủy cùng giao dịch", 99);
            status.setRollbackOnly();
        });
        assertThat(tasks.some(graph, List.of(sent.get(6).id() + 1))).isEmpty();

        // Tác vụ hệ thống của một đồ thị chạy lần lượt, đúng thứ tự gửi, và không hủy được.
        ORDER.clear();
        List<Task> system = new ArrayList<>();
        for (int i = 10; i < 13; i++) {
            system.add(tasks.submitSystem(graph, "waiting", "hệ thống", i));
        }
        await(() -> NOW.get() == 1);
        sleep(100);
        assertThat(NOW.get()).isEqualTo(1);
        assertThatThrownBy(() -> tasks.cancel(graph, system.get(0).id())).hasMessageContaining("không hủy được");
        assertThatThrownBy(() -> tasks.delete(graph, List.of(system.get(0).id())))
                .hasMessageContaining("chưa xóa được");
        GATE.release(2);
        await(() -> status(graph, system.get(2)) == Status.RUNNING);
        assertThat(ORDER).containsExactly(10, 11);

        // TSK-7: xóa đồ thị thì việc đang chạy cũng dừng.
        lifecycle.delete(graph);
        await(() -> NOW.get() == 0);
    }

    @Test
    @DisplayName("Việc bị lỗi: lỗi nghiệp vụ hiện nguyên câu, lỗi khác không lộ chi tiết")
    void failure() {
        Graph graph = graph();
        Task hidden = tasks.submit(graph, "broken", "lỗi máy chủ", 1);
        Task shown = tasks.submit(graph, "broken", "lỗi người dùng", 2);
        Task unknown = tasks.submit(graph, "không có", "loại lạ", 3);
        for (Task task : List.of(hidden, shown, unknown)) {
            await(() -> status(graph, task) == Status.FAILED);
        }
        assertThat(tasks.get(graph, hidden.id()).result()).doesNotContain("123").contains("nhật ký");
        assertThat(tasks.get(graph, shown.id()).result()).isEqualTo("Thiếu đỉnh nguồn");
        tasks.delete(graph, List.of(hidden.id(), shown.id()));
        assertThat(tasks.some(graph, List.of(hidden.id(), shown.id(), unknown.id())))
                .extracting(Task::id)
                .containsExactly(unknown.id());
        Graph other = graph();
        assertThatThrownBy(() -> tasks.get(other, unknown.id())).hasMessageContaining("Không có tác vụ");
    }

    @Test
    @DisplayName("TSK-3: ứng dụng tạm dừng rồi chạy tiếp thì việc trong hàng đợi vẫn được làm")
    void resumes() {
        Graph graph = graph();
        context.pause();
        Task task = tasks.submit(graph, "waiting", "gửi lúc đang tạm dừng", 1);
        sleep(200);
        assertThat(status(graph, task)).isEqualTo(Status.NEW);
        context.restart();
        GATE.release();
        await(() -> status(graph, task) == Status.SUCCESS);
    }

    @Test
    @DisplayName("TSK-3: máy chủ sập ba lần khi đang chạy cùng một việc thì việc đó không được chạy lại nữa; "
            + "tắt đúng cách thì không tính")
    void stopsRepeatingATaskThatKillsTheServer() {
        Graph graph = graph();
        Task task = tasks.submit(graph, "waiting", "việc nặng", 7);
        for (int i = 0; i < 4; i++) {
            await(() -> NOW.get() == 1);
            context.pause();
            assertThat(status(graph, task)).isEqualTo(Status.NEW);
            assertThat(tasks.get(graph, task.id()).attempts()).isZero();
            context.restart();
        }
        await(() -> NOW.get() == 1);
        context.pause();
        jdbc.sql("update task set status = 'RUNNING', attempts = 3 where id = ?")
                .param(task.id())
                .update();
        context.restart();
        await(() -> status(graph, task) == Status.FAILED);
        assertThat(tasks.get(graph, task.id()).result()).contains("tắt đột ngột 3 lần");
        assertThat(NOW.get()).isZero();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}

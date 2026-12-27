# Phần chạy

Thuộc module [`execution`](../execution.md).

Trang này có 5 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`ExecutionEngine.java`](#executionenginejava) | Bean | Chạy câu truy vấn hoặc thuật toán trong mức dùng cho phép. |
| [`HelperThreadPool.java`](#helperthreadpooljava) | Lớp | Những luồng giúp các câu nặng, cả máy chủ dùng chung. |
| [`QueryLimits.java`](#querylimitsjava) | Nhóm cài đặt | Mức dùng tối đa của một câu truy vấn. |
| [`RunningWorkRegistry.java`](#runningworkregistryjava) | Bean | Những câu truy vấn và thuật toán đang chạy, để quản trị xem và dừng khi cần. |
| [`TimeoutInterrupter.java`](#timeoutinterrupterjava) | Lớp | Hết giờ thì ngắt luồng đang chạy câu, vì có những vòng lặp nằm trong thư viện mà `ExecutionBudget` không xen vào được. |

## `ExecutionEngine.java`

*Bean, 180 dòng, `execution/runtime/ExecutionEngine.java`.*

Chạy câu truy vấn hoặc thuật toán trong mức dùng cho phép.

Nơi lắp mọi thứ lại với nhau.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Nhiều luồng cùng chạy: `ExecutionException` (việc giao cho luồng khác bị lỗi), `Executors` (tạo sẵn các kiểu `ExecutorService`), `FutureTask` (công việc có kết quả trả sau), `TimeoutException` (hết thời gian chờ), `LinkedBlockingQueue` (hàng đợi biết chờ), `RejectedExecutionException` (hết chỗ nên không nhận việc), `ScheduledExecutorService` (chạy việc sau một khoảng, hoặc lặp lại), `ThreadPoolExecutor` (một nhóm luồng dùng lại), `TimeUnit` (đơn vị thời gian).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Lõi Spring: `DisposableBean` (có hàm chạy khi ứng dụng tắt).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`ExecutionService`](hop-dong.md#executionservicejava), [`QueryLimits.Limit`](#querylimitsjava), [`ExecutionBudget`](hop-dong.md#executionbudgetjava), [`LimitedGraphSession`](hop-dong.md#limitedgraphsessionjava), [`WriteNeeded`](hop-dong.md#writeneededjava), [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava), [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava).

### Khai báo

```java 32
@Component
public class ExecutionEngine implements ExecutionService, DisposableBean {
    private static final int WAITING = 100;
    private static final Duration FOREVER = Duration.ofDays(365);

    private final GraphDataService data;
    private final QueryLimits limits;
    private final RunningWorkRegistry running;
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("query-clock").factory());
    /**
     * Một câu có thể tính toán liên tục hàng chục giây. Nếu chạy ngay trên luồng ảo của yêu cầu HTTP thì vài câu
     * như vậy đủ chiếm hết các nhân, và mọi yêu cầu khác phải chờ.
     */
    private final ThreadPoolExecutor workers;

    private final HelperThreadPool helperThreadPool;
```

- **Dòng 32.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 33.** `implements`: [`ExecutionService`](hop-dong.md#executionservicejava) (Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả); `DisposableBean` (có hàm chạy khi ứng dụng tắt).
- **Dòng 34.** `private static final int WAITING = 100;`: Số câu được xếp hàng khi mọi luồng đều bận. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 35.** `FOREVER`: một khoảng thời gian.
- **Dòng 37.** `data`: [`GraphDataService`](../graphdata/hop-dong.md#graphdataservicejava). Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 38.** `limits`: [`QueryLimits`](#querylimitsjava). Mức dùng tối đa của một câu truy vấn.
- **Dòng 39.** `running`: [`RunningWorkRegistry`](#runningworkregistryjava). Những câu truy vấn và thuật toán đang chạy, để quản trị xem và dừng khi cần.
- **Dòng 40.** `clock`: chạy việc sau một khoảng, hoặc lặp lại.
- **Dòng 41.** `Thread.ofPlatform().daemon().name("query-clock").factory()`: Luồng `daemon` không giữ chương trình lại khi tắt. Đặt tên để lúc xem danh sách luồng biết nó là gì. `ofPlatform` của `Thread`: luồng thật của hệ điều hành.
- **Dòng 48.** `helperThreadPool`: [`HelperThreadPool`](#helperthreadpooljava). Những luồng giúp các câu nặng, cả máy chủ dùng chung.

### `ExecutionEngine (tạo)`

*Kiểm thử gọi thẳng: `QueryLimitTest`.*

```java 50
public ExecutionEngine(GraphDataService data, QueryLimits limits, RunningWorkRegistry running) {
    this.data = data;
    this.limits = limits;
    this.running = running;
    this.helperThreadPool = new HelperThreadPool(limits.parallel());
    ThreadPoolExecutor pool = new ThreadPoolExecutor(
            limits.workers(),
            limits.workers(),
            1,
            TimeUnit.MINUTES,
            new LinkedBlockingQueue<>(WAITING),
            Thread.ofPlatform().daemon().name("query-", 1).factory());
    pool.allowCoreThreadTimeOut(true);
    this.workers = pool;
}
```

- **Dòng 51.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 55.** `ThreadPoolExecutor pool = new ThreadPoolExecutor(`: Bể luồng cố định 8 luồng. Dùng luồng thật của hệ điều hành chứ không dùng luồng ảo, vì đây là việc tính toán nặng.
- **Dòng 62.** `pool.allowCoreThreadTimeOut(true);`: Rảnh một phút thì trả luồng lại cho hệ điều hành.

### `ExecutionEngine.runNow`

*Làm theo lời hứa của [`ExecutionService.runNow`](hop-dong.md#executionservicejava). Ai gọi: [`AlgorithmService.run`](../algorithm/dich-vu.md#algorithmservicerun), [`AlgorithmService.submit`](../algorithm/dich-vu.md#algorithmservicesubmit), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`AlgorithmService.export`](../algorithm/dich-vu.md#algorithmserviceexport), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind), [`QueryService.run`](../query/hop-dong.md#queryservicerun). Kiểm thử gọi thẳng: `QueryLimitTest`, `LocalAlgorithmsTest`.*

```java 66
@Override
public <T> T runNow(Graph graph, String content, Function<LimitedGraphSession, T> work) {
    return await(deadline -> run(graph, content, work, deadline, null));
}
```

- **Dòng 66.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 68.** Câu được ghi hay chỉ đọc đều dùng chung một hạn tính từ lúc nhận việc.

### `ExecutionEngine.readNow`

*Làm theo lời hứa của [`ExecutionService.readNow`](hop-dong.md#executionservicejava). Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-2), [`GraphSearch.knows`](../ai/tra-loi.md#graphsearchknows), [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`EntityLinker.in`](../ai/viet-cau.md#entitylinkerin), [`ValueSamples.of`](../ai/viet-cau.md#valuesamplesof), [`ExistingVertexFinder.in`](../ai/rut-trich.md#existingvertexfinderin) và 4 chỗ khác. Kiểm thử gọi thẳng: `Lab`, `AnswerTest`.*

```java 71
@Override
public <T> T readNow(Graph graph, String content, Function<LimitedGraphSession, T> work) {
    return await(deadline -> readOnly(() -> data.read(graph, limited(graph, content, work, deadline, null))));
}
```

- **Dòng 73.** Câu chỉ đọc dùng cùng cơ chế xếp hàng và không chuyển thành giao dịch ghi.

### `ExecutionEngine.await`

*Ai gọi: [`ExecutionEngine.runNow`](#executionenginerunnow), [`ExecutionEngine.readNow`](#executionenginereadnow).*

```java 76
private <T> T await(Function<Deadline, T> work) {
    Deadline deadline = new Deadline(limits.direct().time());
    FutureTask<T> answer = new FutureTask<>(CurrentUser.carry(() -> {
        deadline.remaining();
        return work.apply(deadline);
    }));
    try {
        workers.execute(answer);
    } catch (RejectedExecutionException e) {
        throw busy("Đang có quá nhiều câu chờ chạy, hãy thử lại sau ít phút");
    }
    try {
        try {
            return answer.get(deadline.remainingNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            if (workers.remove(answer)) {
                throw busy("Đã hết thời gian chờ trong hàng đợi. Câu chưa chạy, hãy thử lại sau");
            }
            // Luồng đã nhận việc. Không ngắt giữa lúc mở kho hoặc chốt giao dịch SQL.
            // Chính luồng đó kiểm tra cùng hạn trước khi làm và trước khi trả kết quả.
            return answer.get();
        }
    } catch (ExecutionException e) {
        if (e.getCause() instanceof RuntimeException known) {
            throw known;
        }
        throw new IllegalStateException(e.getCause());
    } catch (InterruptedException e) {
        workers.remove(answer);
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Bị dừng khi đang chờ kết quả", e);
    }
}
```

- **Dòng 77.** Tính hạn trước khi vào hàng đợi, dùng đồng hồ đơn điệu.
- **Dòng 78.** Lưu đúng đối tượng FutureTask để khi cần có thể gỡ nó khỏi hàng đợi. CurrentUser.carry chuyển ngữ cảnh đăng nhập.
- **Dòng 84.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 85.** Mã HTTP 429.
- **Dòng 89.** Chỉ đợi phần thời gian còn lại.
- **Dòng 91.** Nếu gỡ được thì câu chưa hề chạy. Trả lỗi bận để người dùng biết có thể thử lại.
- **Dòng 96.** Nếu một luồng đã nhận câu, đợi kết quả thực. Ngắt ở giữa lúc mở kho hoặc chốt SQL có thể làm hỏng phiên.
- **Dòng 99.** `if (e.getCause() instanceof RuntimeException known) {`: Lỗi xảy ra ở luồng kia bị bọc trong `ExecutionException`. Bóc ra để người dùng thấy đúng câu lỗi gốc. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 104.** Nếu bên gọi bị ngắt, bỏ việc chưa chạy khỏi hàng đợi.
- **Dòng 105.** `interrupt` của `Thread`: bảo một luồng dừng lại. Nó chỉ dừng ở chỗ nào có hỏi. `currentThread` của `Thread`: luồng đang chạy đoạn mã này.

### `ExecutionEngine.runInTask`

*Làm theo lời hứa của [`ExecutionService.runInTask`](hop-dong.md#executionservicejava). Ai gọi: [`QueryTask.run`](../query/hop-dong.md#querytaskrun). Kiểm thử gọi thẳng: `QueryLimitTest`.*

```java 110
@Override
public <T> T runInTask(Graph graph, String content, Function<LimitedGraphSession, T> work, Watcher watcher) {
    return run(graph, content, work, new Deadline(limits.task().time()), watcher);
}
```

### `ExecutionEngine.readAll`

*Làm theo lời hứa của [`ExecutionService.readAll`](hop-dong.md#executionservicejava). Ai gọi: [`AlgorithmRun.load`](../algorithm/may-toan-do-thi.md#algorithmrunload), [`AlgorithmRun.read`](../algorithm/may-toan-do-thi.md#algorithmrunread), [`AlgorithmRun.match`](../algorithm/may-toan-do-thi.md#algorithmrunmatch). Kiểm thử gọi thẳng: `SpeedCheck`.*

```java 115
@Override
public <T> T readAll(Graph graph, Function<LimitedGraphSession, T> work, Runnable alive) {
    return readOnly(() -> data.read(
            graph,
            view -> work.apply(new LimitedGraphSession(
                    view,
                    new ExecutionBudget(FOREVER, Long.MAX_VALUE, alive),
                    Integer.MAX_VALUE,
                    helperThreadPool))));
}
```

- **Dòng 121.** `new ExecutionBudget(FOREVER, Long.MAX_VALUE, alive)`: Vẫn có ngân sách, chỉ là rất lớn, để đường hủy qua `alive` vẫn hoạt động.

### `ExecutionEngine.readOnly`

*Ai gọi: [`ExecutionEngine.readNow`](#executionenginereadnow), [`ExecutionEngine.readAll`](#executionenginereadall).*

```java 126
private static <T> T readOnly(Supplier<T> work) {
    try {
        return work.get();
    } catch (WriteNeeded e) {
        throw bad(READ_ONLY);
    }
}
```

### `ExecutionEngine.run`

- `task`: bên cần theo dõi khi câu chạy ở nền, null là câu chạy ngay

*Ai gọi: [`ExecutionEngine.runNow`](#executionenginerunnow), [`ExecutionEngine.runInTask`](#executionenginerunintask).*

```java 135
private <T> T run(
        Graph graph, String content, Function<LimitedGraphSession, T> work, Deadline deadline, Watcher task) {
    Watcher watcher = task == null ? Watcher.NONE : task;
    Function<GraphReadSession, T> limited = limited(graph, content, work, deadline, task);
    try {
        return data.read(graph, limited);
    } catch (WriteNeeded e) {
        deadline.remaining();
        watcher.writing();
    }
    try {
        return data.write(graph, limited::apply);
    } catch (RuntimeException e) {
        watcher.undone();
        throw e;
    }
}
```

- **Dòng 137.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 140.** `return data.read(graph, limited);`: Lần thử thứ nhất: chỉ đọc.
- **Dòng 141.** `} catch (WriteNeeded e) {`: Câu muốn ghi. Lần đọc vừa rồi không để lại gì nên làm lại an toàn.
- **Dòng 142.** Kiểm tra hạn trước khi báo sắp ghi. Chạy lại ở chế độ ghi không được cấp thêm thời gian.
- **Dòng 143.** [`ExecutionService.Watcher.writing`](hop-dong.md#executionservicewatcherwriting): Sắp mở giao dịch ghi.
- **Dòng 146.** [`GraphDataService.write`](../graphdata/hop-dong.md#graphdataservicejava): Ghi trong một giao dịch: được hết hoặc không được gì. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 148.** `watcher.undone();`: Báo cho tác vụ biết là không có gì được ghi, nên chạy lại được.

### `ExecutionEngine.limited`

Bọc việc của người gọi trong ba lớp: chuông, ngân sách, sổ ghi tên. `try (…)` bảo đảm cả ba được dọn dù câu xong hay hỏng.

*Ai gọi: [`ExecutionEngine.readNow`](#executionenginereadnow), [`ExecutionEngine.run`](#executionenginerun).*

```java 153
private <T> Function<GraphReadSession, T> limited(
        Graph graph, String content, Function<LimitedGraphSession, T> work, Deadline deadline, Watcher task) {
    Limit limit = task == null ? limits.direct() : limits.task();
    Watcher watcher = task == null ? Watcher.NONE : task;
    return view -> {
        try (TimeoutInterrupter timeoutInterrupter =
                new TimeoutInterrupter(clock, deadline.remaining(), task == null ? null : task::stopping)) {
            ExecutionBudget executionBudget =
                    new ExecutionBudget(deadline, limit.reads(), () -> timeoutInterrupter.quietly(watcher::alive));
            try (RunningWorkRegistry.Entry _ =
                    running.add(graph, content, task != null, executionBudget, timeoutInterrupter)) {
                T result = work.apply(
                        new LimitedGraphSession(view, executionBudget, limit.results(), helperThreadPool));
                executionBudget.checkTime();
                return result;
            }
        }
    };
}
```

- **Dòng 157.** `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 158.** `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 159.** Đặt báo thức theo thời gian còn lại của cùng yêu cầu.
- **Dòng 161.** Đoạn kiểm tra trạng thái tác vụ được bảo vệ để không ngắt SQL giữa chừng.
- **Dòng 162.** `RunningWorkRegistry.Entry _ =`: Cần nó được đóng nhưng không cần dùng tới, nên tên là `_`.
- **Dòng 166.** Kiểm tra hạn ngay cả khi câu quá ngắn để chạm mốc kiểm tra định kỳ.

### `ExecutionEngine.destroy`

Spring gọi khi tắt ứng dụng. Thứ tự: ngừng nhận câu mới, giải tán luồng giúp việc, tắt đồng hồ.

*Ai gọi: thư viện, qua `DisposableBean.destroy`. Kiểm thử gọi thẳng: `QueryLimitTest`.*

```java 173
@Override
public void destroy() {
    // Không ngắt các câu đang chạy: ngắt đúng lúc đọc ghi SQL thì H2 đóng cả file dữ liệu.
    workers.shutdown();
    helperThreadPool.close();
    clock.shutdownNow();
}
```

- **Dòng 178.** `shutdownNow` của `ExecutorService`: bảo mọi việc dừng ngay.

## `HelperThreadPool.java`

*Lớp, 50 dòng, `execution/runtime/HelperThreadPool.java`.*

Những luồng giúp các câu nặng, cả máy chủ dùng chung. Nhiều nhất là mỗi nhân một luồng: hơn nữa thì chỉ giành nhau.

**Mượn từ thư viện**

- Nhiều luồng cùng chạy: `ExecutorService` (nơi nhận việc và phân cho các luồng), `Executors` (tạo sẵn các kiểu `ExecutorService`), `Semaphore` (số chỗ có hạn, ai đến sau phải chờ).

**Dùng của dự án:** [`HelperThreads`](hop-dong.md#helperthreadsjava), [`LogTrace`](../shared/chung.md#logtracejava).

### Khai báo

```java 12
final class HelperThreadPool implements HelperThreads, AutoCloseable {
    private final ExecutorService threads = Executors.newCachedThreadPool(
            Thread.ofPlatform().daemon().name("query-helper-", 1).factory());
    private final Semaphore free;
    private final int most;
```

- **Dòng 12.** `implements`: [`HelperThreads`](hop-dong.md#helperthreadsjava) (Những luồng rảnh có thể giúp một câu chạy nhanh hơn); `AutoCloseable`.
- **Dòng 13.** `threads`: nơi nhận việc và phân cho các luồng.
- **Dòng 15.** `private final Semaphore free;`: Đèn hiệu đếm: có N vé. Lấy được vé thì chạy, xong thì trả vé.

### `HelperThreadPool (tạo)`

- `parallel`: 0 là nửa số nhân, 1 là không ai giúp

*Ai gọi: [`ExecutionEngine`](#executionengine-tạo). Kiểm thử gọi thẳng: `HelperThreadPoolTest`.*

```java 19
HelperThreadPool(int parallel) {
    int cores = Runtime.getRuntime().availableProcessors();
    int asked = parallel == 0 ? cores / 2 : parallel;
    this.most = asked < 2 ? 0 : asked;
    this.free = new Semaphore(Math.max(cores, most));
}
```

- **Dòng 20.** `availableProcessors` của `Runtime`: số lõi của máy.
- **Dòng 21.** `int asked = parallel == 0 ? cores / 2 : parallel;`: Mặc định dùng nửa số nhân, chừa phần còn lại cho các câu khác và cho hệ điều hành.
- **Dòng 22.** `this.most = asked < 2 ? 0 : asked;`: Máy 2 nhân thì nửa là 1, thêm một người không đáng, coi như không có ai.
- **Dòng 23.** `max` của `Math`: lấy số lớn hơn.

### `HelperThreadPool.most`

*Làm theo lời hứa của [`HelperThreads.most`](hop-dong.md#helperthreadsjava). Ai gọi: [`LimitedGraphSession.helped`](hop-dong.md#limitedgraphsessionhelped), [`ParallelExecutor.Bench.parts`](hop-dong.md#parallelexecutorbenchparts), [`ParallelExecutor.give`](hop-dong.md#parallelexecutorgive), [`ParallelExecutor.next`](hop-dong.md#parallelexecutornext), [`ParallelExecutor.changed`](hop-dong.md#parallelexecutorchanged), [`ParallelExecutor.recruit`](hop-dong.md#parallelexecutorrecruit). Kiểm thử gọi thẳng: `HelperThreadPoolTest`.*

```java 26
@Override
public int most() {
    return most;
}
```

- **Dòng 26.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `HelperThreadPool.run`

*Làm theo lời hứa của [`HelperThreads.run`](hop-dong.md#helperthreadsjava). Ai gọi: [`ParallelExecutor.recruit`](hop-dong.md#parallelexecutorrecruit). Kiểm thử gọi thẳng: `HelperThreadPoolTest`, `ParallelQueryTest`.*

```java 31
@Override
public boolean run(Runnable work) {
    if (!free.tryAcquire()) {
        return false;
    }
    threads.execute(LogTrace.carry(() -> {
        try {
            work.run();
        } finally {
            free.release();
        }
    }));
    return true;
}
```

- **Dòng 33.** `if (!free.tryAcquire()) {`: Hết vé thì về ngay, không đứng chờ.
- **Dòng 36.** Sao chép mã yêu cầu vào nhật ký của luồng hỗ trợ rồi khôi phục khi việc kết thúc.
- **Dòng 39.** `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 40.** `release` của `Semaphore`: trả lại một chỗ.

### `HelperThreadPool.close`

*Ai gọi: [`ExecutionEngine.destroy`](#executionenginedestroy).*

```java 46
@Override
public void close() {
    threads.shutdown();
}
```

## `QueryLimits.java`

*Nhóm cài đặt, 18 dòng, `execution/runtime/QueryLimits.java`.*

Mức dùng tối đa của một câu truy vấn. Các con số nằm trong application.properties.

`@ConfigurationProperties("graph.query")`: Spring đọc mọi dòng `graph.query.…` trong file cấu hình rồi đổ vào `record` này. `graph.query.direct.time=30s` thành `direct().time()`.

- `workers`: số câu chạy ngay cùng lúc, nhiều hơn thì xếp hàng
- `parallel`: thêm nhiều nhất bao nhiêu luồng giúp một câu Cypher: 0 là nửa số nhân của máy, 1 là không chia
- `direct`: mức của câu chạy ngay
- `task`: mức của câu chạy ở nền

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).

### Khai báo

```java 14
@ConfigurationProperties("graph.query")
public record QueryLimits(int workers, int parallel, Limit direct, Limit task) {
```

- **Dòng 14.** [`@ConfigurationProperties`](../annotation.md#configurationproperties) Mỗi trường của record nhận một cài đặt bắt đầu bằng `graph.query.`. Trường `maxGraphs` ứng với `max-graphs`.
- **Dòng 15.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `QueryLimits.Limit`

Một câu được chạy lâu nhất bao nhiêu, đọc nhiều nhất và trả về nhiều nhất bao nhiêu dòng.

```java 17
public record Limit(Duration time, long reads, int results) {}
```

## `RunningWorkRegistry.java`

*Bean, 97 dòng, `execution/runtime/RunningWorkRegistry.java`.*

Những câu truy vấn và thuật toán đang chạy, để quản trị xem và dừng khi cần.

Sổ ghi tên những câu đang chạy. Chỉ nằm trong bộ nhớ: tắt máy thì không còn câu nào chạy nên cũng không cần nhớ.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian), `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Comparator` (cách so sánh hai thứ để sắp thứ tự), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).
- Nhiều luồng cùng chạy: `ConcurrentHashMap` (bảng tra nhiều luồng dùng chung an toàn), `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).

**Dùng của dự án:** [`CurrentUser`](../auth/hop-dong.md#currentuserjava), [`Graph`](../catalog/hop-dong.md#graphjava), [`RunningWork`](hop-dong.md#runningworkjava), [`ExecutionBudget`](hop-dong.md#executionbudgetjava).

### Khai báo

```java 19
@Component
public class RunningWorkRegistry implements RunningWork {
    private static final int LONGEST = 500;
```

- **Dòng 19.** [`@Component`](../annotation.md#component) Spring tạo một đối tượng duy nhất của lớp này lúc khởi động.
- **Dòng 20.** `implements`: [`RunningWork`](hop-dong.md#runningworkjava) (Những việc đang chạy trên các đồ thị).
- **Dòng 66.** `numbers`: số đếm lớn nhiều luồng tăng an toàn.

### `RunningWorkRegistry.Entry`

Một câu đang chạy; đóng lại khi câu xong.

```java 24
final class Entry implements AutoCloseable {
    private final long id = numbers.incrementAndGet();
    private final String username = CurrentUser.name();
    private final LocalDateTime start = LocalDateTime.now();
    private final Graph graph;
    private final String content;
    private final boolean background;
    private final ExecutionBudget executionBudget;
    private final TimeoutInterrupter timeoutInterrupter;
```

- **Dòng 24.** `implements`: `AutoCloseable`.
- **Dòng 25.** `incrementAndGet` của `AtomicLong`: tăng một và lấy số mới, nhiều luồng cùng gọi vẫn đúng.
- **Dòng 27.** `start`: ngày và giờ, không có múi giờ. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 28.** `graph`: [`Graph`](../catalog/hop-dong.md#graphjava).
- **Dòng 31.** `executionBudget`: [`ExecutionBudget`](hop-dong.md#executionbudgetjava). Phần thời gian và số lần đọc mà một câu còn được dùng.
- **Dòng 32.** `timeoutInterrupter`: [`TimeoutInterrupter`](#timeoutinterrupterjava). Hết giờ thì ngắt luồng đang chạy câu, vì có những vòng lặp nằm trong thư viện mà `ExecutionBudget` không xen vào được.

### `RunningWorkRegistry.Entry (tạo)`

*Ai gọi: [`RunningWorkRegistry.add`](#runningworkregistryadd).*

```java 34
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
```

- **Dòng 41.** `content.substring(0, LONGEST) + "…"`: Câu do máy sinh ra có thể dài hàng trăm nghìn ký tự.

### `RunningWorkRegistry.Entry.view`

*Ai gọi: [`RunningWorkRegistry.list`](#runningworkregistrylist).*

```java 47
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
```

- **Dòng 56.** `toMillis` của `Duration`: đổi khoảng thời gian ra phần nghìn giây. `between` của `Duration`: khoảng giữa hai thời điểm.

### `RunningWorkRegistry.Entry.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`.*

```java 60
@Override
public void close() {
    entries.remove(id);
}
```

- **Dòng 60.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `RunningWorkRegistry.add`

*Ai gọi: [`ExecutionEngine.limited`](#executionenginelimited).*

```java 69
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
```

### `RunningWorkRegistry.list`

*Làm theo lời hứa của [`RunningWork.list`](hop-dong.md#runningworkjava). Ai gọi: [`GraphActivityService.running`](../operations/theo-doi.md#graphactivityservicerunning), [`MetricsRecorder.record`](../operations/theo-doi.md#metricsrecorderrecord), [`MonitorService.overview`](../operations/theo-doi.md#monitorserviceoverview). Kiểm thử gọi thẳng: `QueryApiTest`.*

```java 80
@Override
public List<Running> list() {
    return entries.values().stream()
            .map(Entry::view)
            .sorted(Comparator.comparing(Running::startedAt))
            .toList();
}
```

- **Dòng 82.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.
- **Dòng 83.** `map` của `Stream`: đổi từng phần tử thành thứ khác.
- **Dòng 84.** `sorted` của `Stream`: sắp thứ tự. `comparing` của `Comparator`: sắp theo một giá trị của phần tử.
- **Dòng 85.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.

### `RunningWorkRegistry.stop`

*Làm theo lời hứa của [`RunningWork.stop`](hop-dong.md#runningworkjava). Ai gọi: [`GraphActivityService.stop`](../operations/theo-doi.md#graphactivityservicestop).*

```java 88
@Override
public void stop(long id) {
    Entry entry = entries.get(id);
    if (entry == null) {
        throw missing("Câu này đã chạy xong");
    }
    entry.executionBudget.stop();
    entry.timeoutInterrupter.ring();
}
```

- **Dòng 94.** `entry.executionBudget.stop();`: Cách nhẹ: câu tự dừng ở bước kế tiếp.
- **Dòng 95.** `entry.timeoutInterrupter.ring();`: Cách mạnh: ngắt luồng, phòng khi câu đang kẹt trong thư viện.

### `RunningWorkRegistry.numbers`

```java 66
private final AtomicLong numbers = new AtomicLong();
```

### `RunningWorkRegistry.entries`

```java 67
private final Map<Long, Entry> entries = new ConcurrentHashMap<>();
```

- **Dòng 67.** Nhiều luồng thêm và xóa cùng lúc được mà không cần khóa cả bảng.

## `TimeoutInterrupter.java`

*Lớp, 79 dòng, `execution/runtime/TimeoutInterrupter.java`.*

Hết giờ thì ngắt luồng đang chạy câu, vì có những vòng lặp nằm trong thư viện mà `ExecutionBudget` không xen vào được. Chỉ ngắt khi luồng đang ở trong câu: ngắt đúng lúc nó đọc ghi SQL thì H2 sẽ đóng cả file dữ liệu.

Có những vòng lặp nằm trong thư viện TinkerPop hay RocksDB, không gọi `budget.step()`. Cách duy nhất để dừng là **ngắt luồng** từ bên ngoài. Lớp này làm việc đó, và chỉ khi an toàn.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `Future` (kết quả sẽ có sau), `ScheduledExecutorService` (chạy việc sau một khoảng, hoặc lặp lại), `TimeUnit` (đơn vị thời gian).
- Hàm truyền như giá trị: `BooleanSupplier` (không nhận gì, trả đúng/sai).

**Dùng của dự án:** [`ExecutionBudget`](hop-dong.md#executionbudgetjava).

### Khai báo

```java 16
final class TimeoutInterrupter implements AutoCloseable {
    private final Thread thread = Thread.currentThread();
    private final List<Future<?>> timers = new ArrayList<>();
    private boolean on = true;
    private boolean pending;
```

- **Dòng 16.** `implements`: `AutoCloseable`.
- **Dòng 17.** `private final Thread thread = Thread.currentThread();`: Lớp được tạo trên luồng chạy câu, nên đây chính là luồng cần ngắt.
- **Dòng 18.** `timers`: danh sách có thứ tự.
- **Dòng 20.** Ghi nhớ tín hiệu đến trong khoảng không được ngắt.

### `TimeoutInterrupter (tạo)`

- `stopping`: được hỏi mỗi giây; trả lời có thì cũng ngắt, như khi hết giờ. Null là không cần hỏi

*Ai gọi: [`ExecutionEngine.limited`](#executionenginelimited).*

```java 23
TimeoutInterrupter(ScheduledExecutorService clock, Duration time, BooleanSupplier stopping) {
    timers.add(clock.schedule(this::ring, time.toNanos(), TimeUnit.NANOSECONDS));
    if (stopping == null) {
        return;
    }
    timers.add(clock.scheduleWithFixedDelay(
            () -> {
                if (stopping.getAsBoolean()) {
                    ring();
                }
            },
            1,
            1,
            TimeUnit.SECONDS));
}
```

- **Dòng 24.** Đặt giờ theo nano giây để không làm tròn thời gian còn lại xuống mili giây.
- **Dòng 36.** `TimeUnit.SECONDS));`: Mỗi giây hỏi một lần "có ai bảo dừng không".

### `TimeoutInterrupter.quietly`

Làm một việc không được phép bị ngắt giữa chừng.

Bao quanh những việc đọc ghi SQL (ví dụ ghi phần trăm hoàn thành). Trong lúc đó chuông bị tắt.

*Ai gọi: [`ExecutionEngine.limited`](#executionenginelimited).*

```java 40
void quietly(Runnable work) {
    synchronized (this) {
        on = false;
        pending = Thread.interrupted();
    }
    try {
        work.run();
    } finally {
        synchronized (this) {
            on = true;
            if (pending) {
                thread.interrupt();
            }
        }
    }
}
```

- **Dòng 43.** Lưu cả tín hiệu đã đến ngay trước khi khóa được lấy.
- **Dòng 48.** `synchronized`: mỗi lúc chỉ một luồng vào được đoạn này của cùng một đối tượng.
- **Dòng 51.** Khi kết thúc phần cần bảo vệ, phát lại tín hiệu đang chờ.

### `TimeoutInterrupter.close`

*Ai gọi: thư viện, qua `AutoCloseable.close`.*

```java 57
@Override
public void close() {
    timers.forEach(timer -> timer.cancel(false));
    off();
}
```

- **Dòng 57.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 59.** `forEach` của `Iterable`: làm một việc với từng phần tử.

### `TimeoutInterrupter.ring`

Gọi được từ luồng khác, để dừng câu trước khi hết giờ.

*Ai gọi: [`RunningWorkRegistry.stop`](#runningworkregistrystop), [`TimeoutInterrupter`](#timeoutinterrupter-tạo).*

```java 64
synchronized void ring() {
    if (on) {
        thread.interrupt();
    } else {
        pending = true;
    }
}
```

- **Dòng 64.** `synchronized void ring()`: Cùng khóa với `off`. Không thể vừa tắt chuông xong lại bị ngắt.
- **Dòng 68.** Tín hiệu dừng đến khi luồng đang kiểm tra trạng thái tác vụ sẽ được hoãn đến lúc ra khỏi khối bảo vệ.

### `TimeoutInterrupter.off`

*Ai gọi: [`TimeoutInterrupter.quietly`](#timeoutinterrupterquietly), [`TimeoutInterrupter.close`](#timeoutinterrupterclose).*

```java 72
private void off() {
    synchronized (this) {
        on = false;
    }
    // Xóa dấu vết của lần ngắt vừa rồi, nếu có, để việc sau đó không bị dừng oan.
    Thread.interrupted();
}
```

- **Dòng 77.** `Thread.interrupted();`: Hàm này vừa hỏi vừa **xóa** cờ ngắt. Chuông có thể vừa reo ngay trước khi tắt; để cờ lại thì việc sau bị dừng oan.

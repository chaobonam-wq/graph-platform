# Java nâng cao: nhiều luồng và bộ nhớ

Ở trang 1, một người lưu một cạnh. Thực tế thì **lúc An quen Bình được lưu, có người khác đang xóa Bình**, người thứ ba đang chạy một câu truy vấn nặng, và máy chủ sắp hết bộ nhớ. Trang này nói về những tình huống đó.

Đây là phần khó nhất của Java. Lỗi ở đây không hiện ra mỗi lần chạy, nên phải hiểu nguyên nhân chứ không thử mò được.

| Câu hỏi | Mục |
|---|---|
| Hai luồng cùng cộng một số, vì sao mất kết quả? | 2 |
| Nhớ sẵn dữ liệu trong bộ nhớ thì làm sao không trả bản cũ? | 4 |
| Khi nào dùng khóa, và khóa loại nào? | 5 |
| Luồng ảo hay luồng thường? | 7 |
| Hủy một việc đang chạy bằng cách nào? | 9 |
| Vì sao máy còn RAM mà Java vẫn báo hết bộ nhớ? | 10 |
| `@Audit`, `@Allow` hoạt động ra sao? | 11 |
| Java gọi thư viện C++ thế nào? | 12 |

## 1. Bộ nhớ của một chương trình Java

**Nói đơn giản.** Mỗi luồng có một **cuốn sổ tay riêng** (stack) ghi việc đang làm dở. Cả chương trình có một **nhà kho chung** (heap) chứa mọi đối tượng.

```text
 Luồng 1: sổ tay riêng        Luồng 2: sổ tay riêng
 ┌──────────────────┐         ┌──────────────────┐
 │ graph ───────────┼───┐ ┌───┼─── graph         │
 │ attempt = 1      │   │ │   │ attempt = 3      │
 └──────────────────┘   ▼ ▼   └──────────────────┘
              ┌───────────────────────┐
              │  Kho chung (heap)     │
              │  đối tượng Graph      │
              │  Map trong KnownGraphs│
              └───────────────────────┘
```

- Biến `int attempt` trong phương thức nằm ở sổ riêng, không ai khác thấy. Không bao giờ có chuyện tranh chấp.
- Đối tượng tạo bằng `new` nằm trong kho chung. Hai luồng cùng cầm địa chỉ của nó thì cùng sửa được.

Suy ra quy tắc quan trọng nhất của trang này: **chỉ thứ vừa dùng chung vừa thay đổi được mới nguy hiểm**. Record không thay đổi được nên `Graph` đưa cho bao nhiêu luồng cũng an toàn. Đây là lý do lớn nhất khiến dự án dùng nhiều record.

**Dọn rác** (garbage collection) là việc Java tự tìm những đối tượng không còn ai trỏ tới rồi lấy lại chỗ. Bạn không phải tự giải phóng, nhưng giữ địa chỉ quá lâu thì nó không dọn được. Một `Map` chỉ thêm mà không bao giờ xóa chính là rò rỉ bộ nhớ kiểu Java.

## 2. Hai luồng giẫm chân nhau

`dem++` trông như một việc, thực ra là ba: đọc số, cộng một, ghi lại. Hai luồng xen vào nhau giữa ba bước đó:

| Luồng 1 | Luồng 2 | `dem` |
|---|---|---|
| đọc được 5 | | 5 |
| | đọc được 5 | 5 |
| ghi 6 | | 6 |
| | ghi 6 | 6 |

Cộng hai lần mà chỉ tăng một. Gọi là **race condition**: kết quả phụ thuộc ai chạy trước.

```java
// Tự gõ: MatMotLan.java
public class MatMotLan {
    static int dem = 0;

    public static void main(String[] args) throws InterruptedException {
        Runnable tang = () -> {
            for (int i = 0; i < 1_000_000; i++) dem++;
        };
        Thread a = new Thread(tang);
        Thread b = new Thread(tang);
        a.start();
        b.start();
        a.join();
        b.join();
        System.out.println("Mong đợi 2000000, thực tế " + dem);
    }
}
```

Chạy vài lần, mỗi lần một khác. Trên máy viết tài liệu này có lần ra:

```text
Mong đợi 2000000, thực tế 1062231
```

Ba cách sửa, và chỗ dự án dùng mỗi cách:

```java
// Tự gõ: BaCachSua.java
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

public class BaCachSua {
    static final AtomicInteger NGUYEN_TU = new AtomicInteger();
    static final ReentrantLock KHOA = new ReentrantLock();
    static int coKhoa = 0;

    static int rieng() {
        int cuaToi = 0;
        for (int i = 0; i < 1_000_000; i++) cuaToi++;
        return cuaToi;
    }

    public static void main(String[] args) throws InterruptedException {
        int[] phan = new int[2];
        Thread[] luong = new Thread[2];
        for (int t = 0; t < 2; t++) {
            int cho = t;
            luong[t] = new Thread(() -> {
                for (int i = 0; i < 1_000_000; i++) {
                    NGUYEN_TU.incrementAndGet();
                    KHOA.lock();
                    try {
                        coKhoa++;
                    } finally {
                        KHOA.unlock();
                    }
                }
                phan[cho] = rieng();
            });
            luong[t].start();
        }
        for (Thread mot : luong) mot.join();
        System.out.println(NGUYEN_TU.get() + " " + coKhoa + " " + (phan[0] + phan[1]));
    }
}
```

```text
2000000 2000000 2000000
```

| Cách | Khi nào dùng | Trong dự án |
|---|---|---|
| **Số nguyên tử** `Atomic…` | Chỉ một con số | `Ids.next()` cấp mã, `KnownGraphs.generation` |
| **Khóa** | Nhiều thứ phải đổi cùng nhau | `GraphStore`, `ParallelExecutor`, `WriteBehind` |
| **Mỗi luồng làm phần riêng rồi cộng lại** | Tính toán nặng | `QueryMemory`: gom 256 dòng mới báo một lần |

Cách thứ ba nhanh nhất vì các luồng không phải chờ nhau. Đọc hai dòng này trong bộ đếm bộ nhớ của câu truy vấn:

```java
// query/cypher/value/QueryMemory.java
/** Nhiều luồng cùng ghi vào một chỗ thì chậm, nên mỗi luồng gom chừng này rồi mới báo một lần. */
private static final int TOGETHER = 256;
// …
public void keep(long rows) {
    waiting += rows;
    if (Math.abs(waiting) >= TOGETHER) {
        report();
    }
}
```

**Đọc thêm một ví dụ đẹp.** Cấp mã số luôn tăng, không trùng, mà không cần khóa:

```java
// graphdata/model/Ids.java
public static long next() {
    long now = (System.currentTimeMillis() - START) << 12;
    return LAST.updateAndGet(last -> Math.max(last + 1, now));
}
```

`updateAndGet` làm trọn vẹn "đọc, tính, ghi" như một việc. Có người xen vào thì nó tự tính lại. `Math.max(last + 1, now)` bảo đảm số mới luôn lớn hơn số cũ, kể cả khi đồng hồ máy bị chỉnh lùi.

## 3. `volatile`: nhìn thấy thay đổi của người khác

Mỗi nhân CPU có bộ nhớ đệm riêng, và trình biên dịch được phép sắp xếp lại lệnh. Hậu quả: luồng này đổi biến, luồng kia có thể **không bao giờ thấy**. `volatile` buộc mọi luồng nhìn thấy giá trị mới nhất.

```java
// task/application/TaskRunner.java
private volatile boolean started;
```

Luồng quản lý đặt `started = false` khi tắt máy chủ, luồng chọn việc phải thấy ngay để dừng.

> **Hay nhầm.** `volatile` không làm `dem++` an toàn. Nó chỉ lo chuyện **nhìn thấy**, không lo chuyện **trọn vẹn**. Một luồng ghi, nhiều luồng đọc thì `volatile` là đủ. Nhiều luồng cùng ghi thì phải dùng số nguyên tử hoặc khóa.

## 4. Bài toán lớn: nhớ sẵn mà không trả bản cũ

Đây là đoạn mã đáng nghiền ngẫm nhất trang. Mỗi lần đọc hay ghi một đỉnh, dự án phải biết đồ thị đang ở phiên bản nào. Hỏi SQL mỗi lần thì chậm, nên `KnownGraphs` nhớ lại. Nhưng nhớ thì có nguy cơ **cũ**.

**Thử cách ngây thơ.** Đọc SQL rồi cất vào `Map`, ai đổi thì xóa khỏi `Map`. Cách này sai, vì có trình tự sau:

| Bước | Người đọc | Người đổi | Trong `Map` |
|---|---|---|---|
| 1 | hỏi SQL, được **bản 1** | | trống |
| 2 | (đang bận việc khác) | đổi thành **bản 2**, chốt | trống |
| 3 | | xóa khỏi `Map` | trống |
| 4 | cất **bản 1** vào `Map` | | **bản 1: cũ, và nằm đó mãi** |

**Cách của dự án.** Mỗi đồ thị kèm theo một con số `turn`, cứ có ai bắt đầu đổi hoặc đổi xong thì tăng. Người đọc nhớ `turn` lúc bắt đầu, đọc xong so lại. Khác nhau nghĩa là "trong lúc tôi đọc có người đổi", vậy thì không cất:

```java
// catalog/application/KnownGraphs.java
Optional<Graph> find(long id, Supplier<Optional<Graph>> load) {
    long started = generation.get();
    Known known = graphs.getOrDefault(id, Known.NOTHING);
    if (known.graph != null && known.generation == started) {
        return Optional.of(known.graph);
    }
    Optional<Graph> loaded = load.get();
    loaded.ifPresent(graph -> graphs.compute(id, (key, now) -> {
        Known current = now == null ? Known.NOTHING : now;
        boolean same = current.turn == known.turn && current.changing == 0 && current.generation <= started;
        return same ? new Known(started, known.turn, 0, graph) : now;
    }));
    return loaded;
}
// …
private void turn(long id, int more) {
    graphs.compute(id, (key, now) -> {
        Known before = now == null ? Known.NOTHING : now;
        return new Known(before.generation, before.turn + 1, before.changing + more, null);
    });
}
```

Chạy lại trình tự trên với cách này:

| Bước | Người đọc | Người đổi | `turn` |
|---|---|---|---|
| 1 | nhớ `turn` = 0, hỏi SQL được bản 1 | | 0 |
| 2 | | báo sắp đổi (`changing`) | 1 |
| 3 | | chốt bản 2, báo xong (`changed`) | 2 |
| 4 | so 0 với 2: khác, **không cất** | | 2 |

Ba chi tiết nên để ý:

- `ConcurrentHashMap.compute` chạy đoạn lambda **trọn vẹn cho từng khóa**: trong lúc đó không luồng nào khác đụng được vào khóa này. Nếu tách thành `get` rồi `put` thì lại có kẽ hở như `dem++`.
- `changing` là số người đang đổi. Còn người đang đổi thì ai hỏi cũng đọc thẳng SQL.
- `generation` dùng khi máy chủ này vừa lên làm máy chính: tăng một số là mọi thứ đã nhớ thành vô hiệu, không cần xóa từng cái.

Bài kiểm thử cho 4 luồng đọc và 1 luồng đổi 200.000 lần, rồi đếm số lần thấy bản cũ. Phải bằng 0:

```java
// catalog/application/KnownGraphsTest.java
long committed = sql.get();
long seen = known.find(1, () -> Optional.of(version(sql.get())))
        .orElseThrow()
        .version();
if (seen < committed) {
    stale.incrementAndGet();
}
// …
assertThat(stale).hasValue(0);
```

> **Tự làm.** Trong `find`, thử đổi điều kiện `same` thành `true` rồi chạy `mvn test -Dtest=KnownGraphsTest`. Ít nhất một bài sẽ hỏng. Xem bài nào và đối chiếu với bảng ở trên. Nhớ đổi lại sau khi xong.

## 5. Khóa

**Khóa thường** (`ReentrantLock`): một lúc chỉ một người vào. Luôn viết theo đúng khuôn này, vì quên `unlock` khi có lỗi thì cả hệ thống đứng:

```java
// store/engine/GraphStore.java
private static <T> T holding(Lock lock, Supplier<T> work) {
    lock.lock();
    try {
        return work.get();
    } finally {
        lock.unlock();
    }
}
```

**Khóa đọc và ghi** (`ReentrantReadWriteLock`): nhiều người đọc cùng lúc được, người ghi thì phải một mình. Giống thư viện: ai cũng vào đọc được, nhưng lúc sơn lại phòng thì mọi người phải ra.

`GraphStore` dùng ý tưởng này theo cách khéo: "đọc" nghĩa là **đang dùng kho**, "ghi" nghĩa là **đóng kho**.

```java
// store/engine/GraphStore.java
/** Ai đang dùng kho thì giữ khóa đọc, đóng kho thì cần khóa ghi. Nhờ vậy kho không bị đóng giữa chừng. */
private final ReentrantReadWriteLock use = new ReentrantReadWriteLock();
// …
private <T> T using(Supplier<T> work) {
    return holding(use.readLock(), () -> {
        if (closed) {
            throw new StoreClosedException();
        }
        return work.get();
    });
}
```

Mọi câu truy vấn đều giữ khóa đọc nên chạy song song thoải mái. Lúc tắt máy chủ, `close()` xin khóa ghi, tức là **chờ mọi câu đang chạy xong**, rồi mới đóng. Thiếu khóa này thì có câu đang đọc mà kho bị đóng, và vì phía dưới là thư viện C++ nên cả tiến trình Java sập chứ không chỉ báo lỗi.

**Khóa trong cơ sở dữ liệu.** Khóa của Java chỉ có tác dụng trong một máy chủ. Khi cần giữ **một dòng dữ liệu** thì dùng khóa của kho:

```java
// graphdata/write/EndpointValidator.java
/** Giữ đỉnh ở đầu cạnh để không ai xóa được trong lúc đang nối, rồi kiểm tra loại của nó. */
private void require(String which, VertexLabel label, Object id) {
    VertexLabel before = known.get(id);
    if (before != null && before.id() == label.id()) {
        return;
    }
    byte[] key = ElementCodec.vertexKey(id);
    byte[] content = tx.share(Table.VERTEX, key);
```

Đang thêm cạnh An → Bình thì cả hai đỉnh bị giữ tới hết giao dịch, nên Bình không thể bị xóa ở giữa. Đây cũng là kiểu khóa đọc và ghi: `share` thì nhiều người cùng giữ được (cả trăm người cùng nối vào Bình không phải chờ nhau), còn `lock` thì chỉ một người, dùng khi sửa hoặc xóa.

## 6. Khóa chéo (deadlock)

Hai người, hai chìa khóa. Người thứ nhất cầm chìa A chờ chìa B, người thứ hai cầm chìa B chờ chìa A. Cả hai chờ mãi mãi.

```java
// Tự gõ: KhoaCheo.java
import java.lang.management.ManagementFactory;
import java.util.concurrent.CountDownLatch;

public class KhoaCheo {
    static Thread giu(Object truoc, Object sau, CountDownLatch caHai) {
        Thread luong = new Thread(() -> {
            synchronized (truoc) {
                caHai.countDown();
                try {
                    caHai.await();
                } catch (InterruptedException e) {
                    return;
                }
                synchronized (sau) {
                    System.out.println("không bao giờ in ra dòng này");
                }
            }
        });
        luong.setDaemon(true);
        luong.start();
        return luong;
    }

    public static void main(String[] args) throws InterruptedException {
        Object an = new Object();
        Object binh = new Object();
        CountDownLatch caHai = new CountDownLatch(2);
        giu(an, binh, caHai);
        giu(binh, an, caHai);
        caHai.await();
        long[] ket = null;
        while (ket == null) {
            Thread.sleep(50);
            ket = ManagementFactory.getThreadMXBean().findDeadlockedThreads();
        }
        System.out.println("Java tìm thấy " + ket.length + " luồng đang chờ nhau mãi");
    }
}
```

```text
Java tìm thấy 2 luồng đang chờ nhau mãi
```

Ba cách phòng thường gặp:

1. **Luôn khóa theo cùng một thứ tự.** Cách trong sách vở, tốt khi biết trước phải khóa những gì. Kho đồ thị không dùng được cách này: mỗi câu ghi đụng tới các đỉnh theo thứ tự riêng, không ai biết trước. Nên dự án dựa vào hai cách sau.
2. **Chờ có giới hạn.** Giao dịch con trong `StoreTransaction` chỉ chờ khóa 100 mili giây (`setLockTimeout(100)`).
3. **Phát hiện rồi làm lại.** RocksDB được bật `setDeadlockDetect(true)`. Phát hiện chờ vòng thì một bên bị hủy, và `StoreSessions.write` chạy lại từ đầu, tối đa 10 lần.

Để ý khi làm lại, dự án nghỉ một khoảng **ngẫu nhiên**. Nghỉ đều nhau thì hai bên lại đụng nhau đúng lúc đó:

```java
// store/session/StoreSessions.java
// Chờ một lúc ngẫu nhiên để hai giao dịch vừa đụng nhau không đụng lại đúng lúc đó.
Thread.sleep(ThreadLocalRandom.current().nextInt(5 * attempt) + 1);
```

> **Khi nào nên làm lại?** Chỉ khi lỗi là **tạm thời** (đụng nhau, mạng chớp) và làm hai lần không gây hại. Lỗi "tên này đã có" mà làm lại thì vẫn lỗi. Vì vậy `write` chỉ bắt `ConflictException`, không bắt mọi thứ.

## 7. Luồng thường, bể luồng và luồng ảo

**Luồng thường** (platform thread) là luồng của hệ điều hành, mỗi cái tốn chừng một megabyte và số lượng có hạn. **Luồng ảo** (virtual thread, có từ Java 21) rất nhẹ, tạo hàng trăm nghìn cái được. Lúc luồng ảo chờ mạng hay chờ đĩa, nó nhường nhân CPU cho luồng khác.

```java
// Tự gõ: MuoiNghinLuong.java
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MuoiNghinLuong {
    public static void main(String[] args) {
        AtomicInteger xong = new AtomicInteger();
        long batDau = System.nanoTime();
        try (ExecutorService luong = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 10_000; i++) {
                luong.submit(() -> {
                    Thread.sleep(Duration.ofSeconds(1));
                    return xong.incrementAndGet();
                });
            }
        }
        long giay = Duration.ofNanos(System.nanoTime() - batDau).toSeconds();
        System.out.println(xong.get() + " việc, mỗi việc chờ 1 giây, tổng cộng dưới " + (giay + 1) + " giây");
    }
}
```

Con số cuối mỗi máy một khác:

```text
10000 việc, mỗi việc chờ 1 giây, tổng cộng dưới 2 giây
```

Chạy lần lượt thì mất 10.000 giây. Vậy cứ dùng luồng ảo cho mọi thứ? **Không.** Đọc chú thích này trong bộ máy chạy truy vấn:

```java
// execution/runtime/ExecutionEngine.java
/** Chạy câu truy vấn hoặc thuật toán trong mức dùng cho phép. */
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
    private final ExecutorService workers;
// …
ThreadPoolExecutor pool = new ThreadPoolExecutor(
        limits.workers(),
        limits.workers(),
        1,
        TimeUnit.MINUTES,
        new LinkedBlockingQueue<>(WAITING),
        Thread.ofPlatform().daemon().name("query-", 1).factory());
pool.allowCoreThreadTimeOut(true);
this.workers = pool;
```

| Việc | Bản chất | Dự án chọn | Ở đâu |
|---|---|---|---|
| Nhận yêu cầu HTTP | Chủ yếu chờ | Luồng ảo | `spring.threads.virtual.enabled=true` |
| Hỏi nhiều nguồn cho AI | Chờ mô hình trả lời | Luồng ảo, mỗi việc một luồng | `AnswerService` |
| Chạy truy vấn | Tính liên tục | Bể 8 luồng thường, tối đa 100 câu chờ | `ExecutionEngine` |
| Chạy tác vụ nền | Tính liên tục | Bể 4 luồng thường | `TaskRunner` |

**Vì sao hàng chờ phải có giới hạn?** `new LinkedBlockingQueue<>(100)`: đã có 100 câu chờ thì câu thứ 101 bị từ chối ngay với lời nhắn "hãy thử lại sau ít phút". Hàng chờ vô hạn thì máy chủ nhận mãi cho đến khi hết bộ nhớ, và **mọi người** cùng hỏng.

**`Semaphore`: số vé có hạn.** Các luồng giúp việc dùng chung cho cả máy chủ. Còn vé thì được giúp, hết vé thì tự làm một mình, không chờ:

```java
// execution/runtime/HelperThreadPool.java
public boolean run(Runnable work) {
    if (!free.tryAcquire()) {
        return false;
    }
    threads.execute(() -> {
        try {
            work.run();
        } finally {
            free.release();
        }
    });
    return true;
}
```

`release` nằm trong `finally`. Quên trả vé khi có lỗi thì số vé cạn dần, sau vài ngày máy chủ tự nhiên chậm mà không ai hiểu vì sao.

## 8. Chờ kết quả: `Future` và `CompletableFuture`

`submit` trả về một `Future`, là tờ giấy hẹn. Gọi `get()` là đứng chờ tới khi có hàng:

```java
// execution/runtime/ExecutionEngine.java
    answer = workers.submit(CurrentUser.carry(work));
} catch (RejectedExecutionException e) {
    throw busy("Đang có quá nhiều câu chờ chạy, hãy thử lại sau ít phút");
}
// …
    return answer.get();
} catch (ExecutionException e) {
    if (e.getCause() instanceof RuntimeException known) {
        throw known;
    }
```

Chỗ này có hai bài học:

- Lỗi trong luồng khác được bọc trong `ExecutionException`. Phải mở ra bằng `getCause()` thì người dùng mới thấy câu báo lỗi thật.
- `CurrentUser.carry(work)`: người đang đăng nhập được gắn với **luồng** (kiểu `ThreadLocal`). Chuyển việc sang luồng khác mà không mang theo thì bên kia không biết đang làm cho ai. Dự án chọn cách an toàn: quên mang thì **báo lỗi**, chứ không coi như có đủ quyền.

`CompletableFuture` mạnh hơn ở chỗ ghép được nhiều giấy hẹn. Gửi nhiều tin sang Kafka rồi chờ tất cả tới nơi:

```java
// ingest/publish/integration/ChangeSender.java
kafka.flush();
CompletableFuture.allOf(sending.toArray(CompletableFuture[]::new)).join();
```

## 9. Hủy một việc đang chạy

Java **không** có cách an toàn để giết một luồng. Muốn dừng thì hai bên phải hợp tác: bên ngoài đặt cờ, bên trong thỉnh thoảng nhìn cờ.

Một câu truy vấn trong dự án dừng lại vì ba lý do: người dùng bấm hủy, quá giờ, đọc quá nhiều. Cả ba được kiểm ở cùng một chỗ là `ExecutionBudget`, mỗi khi đọc thêm dữ liệu. Tác vụ nền cũng vậy, và khi tắt máy chủ thì trình tự là:

```java
// task/application/TaskRunner.java
public void stop() {
    started = false;
    chooser.shutdownNow();
    workers.shutdown();
    try {
        if (!workers.awaitTermination(20, TimeUnit.SECONDS)) {
            LOG.warn("Còn {} tác vụ chưa kịp dừng", running.size());
        }
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}
```

1. Đặt cờ `started = false`.
2. Không nhận việc mới (`shutdown`).
3. Chờ việc đang dở tối đa 20 giây.
4. Việc nào chưa xong thì trả lại hàng đợi, lần sau làm lại.

> **Hay nhầm.** Bắt `InterruptedException` rồi bỏ trống. Như vậy là nuốt mất tín hiệu dừng. Phải gọi lại `Thread.currentThread().interrupt()` để bên ngoài còn biết, như dòng cuối ở trên.

## 10. Khi sắp hết bộ nhớ

**Vì sao máy còn RAM mà Java báo `OutOfMemoryError`?** Vì Java chỉ được dùng một phần định trước:

| Vùng | Chứa gì | Giới hạn bởi |
|---|---|---|
| Heap | Mọi đối tượng Java | `-Xmx`. Không đặt thì mặc định một phần tư RAM |
| Metaspace | Thông tin về các lớp | Lớn dần theo số lớp |
| Stack | Sổ tay của từng luồng | `-Xss` cho mỗi luồng |
| Bộ nhớ ngoài | RocksDB (C++), buffer của mạng | Thư viện tự quản, **không nằm trong heap** |

Vì vậy đừng đặt `-Xmx` bằng cả RAM của máy: phải chừa chỗ cho RocksDB và hệ điều hành. `Dockerfile` của dự án đặt `-XX:MaxRAMPercentage=50` với đúng lý do này.

**Từ chối sớm còn hơn cùng chết.** `MemoryGuard` biết bộ nhớ đã quá mức chưa, còn `MemoryInterceptor` đứng ở cửa vào của mọi yêu cầu và hỏi nó:

```java
// operations/monitor/application/MemoryGuard.java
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
```

```java
// operations/monitor/web/MemoryInterceptor.java
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    // Lượt ASYNC là phần kết của một yêu cầu đã nhận từ trước, phải để nó trả lời cho xong.
    boolean finishing = request.getDispatcherType() == DispatcherType.ASYNC;
    if (!finishing && memory.isFull()) {
        throw busy("Máy chủ sắp hết bộ nhớ nên tạm không nhận việc mới, hãy thử lại sau ít phút");
    }
    return true;
}
```

Đọc kỹ, có ba ý hay:

- Bộ nhớ "đang dùng" luôn gồm cả rác chưa dọn, nên nhìn con số đó là bị lừa. Phải xem phần còn lại **ngay sau khi dọn rác** (`kept`).
- `compareAndSet(last, now)`: nhiều yêu cầu cùng tới lúc này thì chỉ **một** cái được đi dọn. Ai đổi được số trước thì người đó làm.
- Yêu cầu bị từ chối nhận câu "hãy thử lại sau ít phút". Những người đang làm dở vẫn làm xong được.

Còn `QueryMemory` thì canh từng câu truy vấn: một câu không được giữ quá phần của nó. Ví dụ câu sắp xếp mười triệu dòng sẽ bị dừng, tám câu khác không bị ảnh hưởng.

## 11. Chú thích (annotation) và phản xạ (reflection)

**Nói đơn giản.** Annotation là tờ giấy nhớ dán lên mã. Bản thân nó không làm gì. Phải có người **đi đọc** thì mới có tác dụng. Đọc cấu trúc của chính chương trình lúc đang chạy gọi là phản xạ.

Đây là tờ giấy nhớ của dự án:

```java
// web/api/Audit.java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {
// …
String value();
```

- `@Target(METHOD)`: chỉ dán được lên phương thức.
- `@Retention(RUNTIME)`: giữ lại tới lúc chạy. Quên dòng này thì lúc chạy không ai thấy nó.

Người dán: `@Audit("Xóa đồ thị")` phía trên phương thức `delete` trong `GraphController`. Người đọc là một lớp đứng giữa đường của mọi yêu cầu:

```java
// operations/audit/web/AuditInterceptor.java
Audit audit = handler instanceof HandlerMethod method ? method.getMethodAnnotation(Audit.class) : null;
Audit.Done done = (Audit.Done) request.getAttribute(Audit.DONE);
String what = describeAction(done, audit);
if (what.isEmpty()) {
    return;
}
```

Tự làm một bản thu nhỏ để hết thấy bí ẩn:

```java
// Tự gõ: GiayNho.java
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;

public class GiayNho {
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface GhiSo {
        String value();
    }

    static class DieuKhien {
        @GhiSo("Tạo đồ thị")
        public String tao(String ten) {
            return "đã tạo " + ten;
        }

        public String xem(String ten) {
            return "đang xem " + ten;
        }
    }

    public static void main(String[] args) throws Exception {
        DieuKhien doiTuong = new DieuKhien();
        Method[] tatCa = DieuKhien.class.getDeclaredMethods();
        Arrays.sort(tatCa, Comparator.comparing(Method::getName));
        for (Method viec : tatCa) {
            Object ketQua = viec.invoke(doiTuong, "hoc_tap");
            GhiSo nhan = viec.getAnnotation(GhiSo.class);
            System.out.println(ketQua + (nhan == null ? "" : "  → ghi sổ: " + nhan.value()));
        }
    }
}
```

```text
đã tạo hoc_tap  → ghi sổ: Tạo đồ thị
đang xem hoc_tap
```

Spring làm đúng như vậy với `@GetMapping`, `@Service`, `@Transactional`, chỉ là nhiều hơn.

**Annotation lồng nhau.** `@Allow.SpaceAdmin` của dự án mang trên mình một annotation của Spring Security:

```java
// auth/api/Allow.java
@PreAuthorize("@permissions.admin(#space)")
public @interface SpaceAdmin {}

```

Người viết controller chỉ cần nhớ tên dễ hiểu `@Allow.SpaceAdmin`. Biểu thức kiểm quyền nằm ở đúng một chỗ.

## 12. JNI: khi Java gọi C++

RocksDB viết bằng C++. Thư viện `rocksdbjni` có sẵn cầu nối (JNI) nên dự án **dùng** JNI chứ không tự viết. Nhưng vẫn phải hiểu hai hệ quả:

**Thứ nhất, bộ dọn rác không lo giúp.** Bộ nhớ do C++ xin thì C++ phải trả. Quên đóng là rò rỉ, và nhìn heap không thấy gì lạ. Vì vậy mọi thứ của RocksDB đều nằm trong `try (…)` hoặc có `close()`:

```java
// store/session/SnapshotReader.java
public void close() {
    super.close();
    options.close();
    db.releaseSnapshot(snapshot);
}
```

Thứ tự đóng cũng quan trọng: đóng cái đang dùng trước, trả ảnh chụp sau.

**Thứ hai, lỗi bên C++ làm sập cả tiến trình.** Dùng đối tượng đã đóng ở Java thì ra exception. Dùng con trỏ đã giải phóng ở C++ thì cả máy chủ tắt ngay. Đó là lý do `GraphStore` có khóa `use` ở mục 5.

Từ Java 24, chương trình nào gọi mã ngoài phải khai báo, nếu không thì bị cảnh báo. Dự án khai bằng tham số `--enable-native-access=ALL-UNNAMED` trong `pom.xml`.

## 13. Kiểm thử chuyện nhiều luồng

Lỗi nhiều luồng hiếm khi hiện ra. Muốn nó hiện thì phải **xếp cho các luồng xuất phát cùng lúc**. `CountDownLatch` là phát súng lệnh: mọi luồng đứng chờ ở `await`, gọi `countDown` một phát thì tất cả cùng chạy.

Bài kiểm thử sau cho 6 người cùng tạo đồ thị trong một không gian chỉ cho phép 3:

```java
// catalog/application/GraphServiceTest.java
CountDownLatch start = new CountDownLatch(1);
try (ExecutorService threads = Executors.newFixedThreadPool(6)) {
    List<Future<Boolean>> all = IntStream.range(0, 6)
            .mapToObj(i -> threads.submit(CurrentUser.carry(() -> {
                start.await();
                try {
                    graphs.create("it_cho", "g" + i, null, null);
                    return true;
                } catch (DomainException e) {
                    assertThat(e).hasMessageContaining("đã đủ 3 đồ thị");
                    return false;
                }
            })))
            .toList();
    start.countDown();
    int created = 0;
    for (Future<Boolean> one : all) {
        created += one.get() ? 1 : 0;
    }
    assertThat(created).isEqualTo(3);
```

Nếu kiểm giới hạn theo cách ngây thơ (đếm, thấy còn chỗ, tạo) thì cả 6 người cùng đếm được 0 và cùng tạo. Cách đúng là giữ dòng của không gian trong SQL **trước** khi đếm. Bạn sẽ gặp lại chuyện này ở trang 3, mục giao dịch.

## 14. Bài tập

1. Trong `MatMotLan.java`, thêm `volatile` vào `dem`. Kết quả đã đúng 2.000.000 chưa? Vì sao?
2. `HelperThreadPool.run` trả về `false` khi hết vé thay vì chờ. Điều gì có thể xảy ra nếu nó chờ? Gợi ý: người đang chờ có thể chính là người đang giữ vé của câu khác.
3. Vì sao `ExecutionEngine` không dùng luồng ảo cho truy vấn?
4. `GraphStatistics` có dòng chú thích "Hỏi phiên bản trước khi đếm". Nếu đảo lại, đếm trước rồi mới hỏi phiên bản, hãy vẽ một trình tự làm nó nhớ sai.
5. Viết lại `GiayNho.java`: thêm `boolean thuong() default false` cho `@GhiSo`, việc nào đánh dấu `thuong = true` thì in thêm "(gom lại ghi sau)". So với `Audit.often`.

### Lời giải

1. Chưa. `volatile` chỉ bảo đảm nhìn thấy số mới nhất. Ba bước đọc, cộng, ghi vẫn bị xen giữa.
2. Có thể khóa chéo: câu A giữ hết vé và chờ kết quả của câu B, câu B lại chờ vé. Không có vé thì tự làm một mình tuy chậm hơn nhưng luôn xong.
3. Truy vấn tính toán liên tục, không nhường nhân CPU. Vài câu nặng trên luồng ảo là chiếm hết các nhân dành cho luồng ảo, kéo theo mọi yêu cầu HTTP khác đứng chờ.
4. Đếm được 100 đỉnh ở phiên bản 7. Có người thêm một đỉnh, kho lên phiên bản 8. Giờ mới hỏi phiên bản, được 8, và nhớ "phiên bản 8 có 100 đỉnh". Từ đó ai hỏi cũng nhận 100, sai cho tới lần ghi sau. Hỏi trước thì nhớ "phiên bản 7 có 100", lần sau thấy phiên bản 8 nên đếm lại.
5. Đọc `nhan.thuong()` trong vòng lặp và nối thêm chữ khi `true`.

## 15. Nhớ lại nhanh

- Không dùng chung, hoặc không thay đổi, thì không có tranh chấp.
- Một con số: `Atomic…`. Nhiều thứ đổi cùng nhau: khóa, nhớ `finally`.
- Chờ nhiều thì luồng ảo. Tính nhiều thì bể luồng thường có giới hạn.
- Hàng chờ nào cũng phải có đáy.
- Nhớ sẵn dữ liệu thì phải trả lời được: "nếu có người đổi đúng lúc tôi đang đọc thì sao?".

[Trang sau](03-spring.md): ai tạo ra các đối tượng, ai mở và đóng giao dịch hộ bạn.

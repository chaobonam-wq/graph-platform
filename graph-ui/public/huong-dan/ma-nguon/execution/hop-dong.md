# Hợp đồng, phiên có giới hạn và cách nối bảng

Thuộc module [`execution`](../execution.md).

Trang này có 13 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`execution/package-info.java`](#executionpackage-infojava) | Khai báo package | Chạy một việc có giới hạn: bao lâu, đọc bao nhiêu, bao nhiêu việc cùng lúc, dừng giữa chừng được. |
| [`execution/api/package-info.java`](#executionapipackage-infojava) | Khai báo package | Hợp đồng của miền với các miền khác. |
| [`ExecutionService.java`](#executionservicejava) | Interface | Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả. |
| [`RunningWork.java`](#runningworkjava) | Interface | Những việc đang chạy trên các đồ thị. |
| [`execution/session/package-info.java`](#executionsessionpackage-infojava) | Khai báo package | Những gì một câu đang chạy cầm trong tay: đồ thị đã đặt mức dùng, thời gian và số lần đọc còn lại, các luồng giúp việc, và hình đang vẽ dần. |
| [`DrawableGraph.java`](#drawablegraphjava) | Lớp | Một phần đồ thị đủ nhỏ để vẽ được. |
| [`ExecutionBudget.java`](#executionbudgetjava) | Lớp | Phần thời gian và số lần đọc mà một câu còn được dùng. |
| [`HelperThreads.java`](#helperthreadsjava) | Interface | Những luồng rảnh có thể giúp một câu chạy nhanh hơn. |
| [`LimitedGraphSession.java`](#limitedgraphsessionjava) | Lớp | Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`. |
| [`ParallelExecutor.java`](#parallelexecutorjava) | Lớp | Chạy một câu trên nhiều luồng mà kết quả y như trên một luồng (mẫu *Morsel-Driven Parallelism*). |
| [`WriteNeeded.java`](#writeneededjava) | Loại lỗi | Câu đang chạy ở chế độ chỉ đọc nhưng lại cần ghi. |
| [`execution/traversal/package-info.java`](#executiontraversalpackage-infojava) | Khai báo package | Cách đi trong đồ thị mà Cypher, các thuật toán và phần AI cùng dùng, nên phải nằm dưới cả ba. |
| [`ShortestPaths.java`](#shortestpathsjava) | Lớp | Tìm những đường ít cạnh nhất giữa hai đỉnh. |

## `execution/package-info.java`

Chạy một việc có giới hạn: bao lâu, đọc bao nhiêu, bao nhiêu việc cùng lúc, dừng giữa chừng được. Truy vấn và thuật
toán đều chạy qua đây, bằng `ExecutionService`.
- `api`: cửa vào: chạy một việc, và xem những việc đang chạy
- `session`: thứ mà việc đang chạy cầm trong tay: đồ thị đã đặt mức dùng, phần giờ còn lại, luồng giúp
- `traversal`: cách đi trong đồ thị mà truy vấn, thuật toán và AI cùng dùng
- `runtime`: phần thực hiện: giữ chỗ, đặt giờ, theo dõi việc đang chạy

```java 12
@ApplicationModule(
        allowedDependencies = {
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "catalog::model",
            "auth::api",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.execution;
```

- **Dòng 12.** [`@ApplicationModule`](../annotation.md#applicationmodule) Chỉ được gọi các nhóm `graphdata::api`, `graphdata::model`, `schema::model`, `catalog::model`, `auth::api`, `shared::runtime`, `shared::error`.

## `execution/api/package-info.java`

Hợp đồng của miền với các miền khác. Không gọi vào phần thực hiện.

```java 2
@NamedInterface("api")
package vn.graphplatform.execution.api;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `api`. Module khác khai `tên-module::api` thì mới được dùng.

## `ExecutionService.java`

*Interface, 53 dòng, `execution/api/ExecutionService.java`.*

Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả.

Hợp đồng của module. Có bốn cách chạy, khác nhau ở hai điểm: ai chờ kết quả, và có được ghi không.

| Hàm | Dùng cho | Mức giới hạn |
|---|---|---|
| `runNow` | Câu truy vấn gõ trên màn hình, thuật toán chạy ngay | chạy ngay |
| `readNow` | Câu do AI viết, tìm nhanh, xem kế hoạch chạy | chạy ngay, cấm ghi |
| `runInTask` | Câu gửi ra chạy nền | chạy ở nền |
| `readAll` | Việc nền phải xem cả đồ thị | không giới hạn |

**Mượn từ thư viện**

- Hàm truyền như giá trị: `Function` (một vào, một ra).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`LimitedGraphSession`](#limitedgraphsessionjava).

### Khai báo

```java 8
public interface ExecutionService {
    /** Câu báo lỗi khi một việc chỉ được đọc lại định ghi. */
    String READ_ONLY = "Ở đây chỉ được đọc, không được sửa dữ liệu";
```

- **Dòng 8.** `interface`: chỉ hứa có những hàm nào. Phần làm nằm ở lớp khác.
- **Dòng 10.** `String READ_ONLY =`: Câu lỗi để ở hợp đồng vì cả nơi ném lẫn bài kiểm thử đều cần nó.

### `ExecutionService.Watcher`

Bên gọi muốn biết hoặc can thiệp vào những lúc nào khi câu đang chạy.

Bên gọi muốn được báo thì cài đặt giao diện này. Mọi hàm đều có sẵn thân rỗng (`default`), nên chỉ viết hàm nào cần.

```java 13
interface Watcher {
    Watcher NONE = new Watcher() {};
```

- **Dòng 14.** `Watcher NONE = new Watcher() {`: Một đối tượng không làm gì cả. Dùng nó thay cho null thì không nơi nào phải kiểm null.

### `ExecutionService.Watcher.alive`

Gọi đều đặn; ném lỗi ra thì câu dừng.

*Ai gọi: [`ExecutionEngine.limited`](chay.md#executionenginelimited).*

```java 17
default void alive() {}
```

### `ExecutionService.Watcher.stopping`

Có phải dừng không. Được hỏi từ luồng khác, mỗi giây một lần, để dừng cả khi câu đang kẹt trong một vòng lặp của thư viện.

*Ai gọi: [`ExecutionEngine.limited`](chay.md#executionenginelimited).*

```java 23
default boolean stopping() {
    return false;
}
```

### `ExecutionService.Watcher.writing`

Sắp mở giao dịch ghi.

*Ai gọi: [`ExecutionEngine.run`](chay.md#executionenginerun).*

```java 28
default void writing() {}
```

### `ExecutionService.Watcher.undone`

Giao dịch ghi đã bị hủy, không có gì được ghi.

*Ai gọi: [`ExecutionEngine.run`](chay.md#executionenginerun).*

```java 31
default void undone() {}
```

### `ExecutionService.runNow`

```java 39
<T> T runNow(Graph graph, String content, Function<LimitedGraphSession, T> work);
```

### `ExecutionService.readNow`

```java 42
<T> T readNow(Graph graph, String content, Function<LimitedGraphSession, T> work);
```

### `ExecutionService.runInTask`

```java 45
<T> T runInTask(Graph graph, String content, Function<LimitedGraphSession, T> work, Watcher watcher);
```

- **Dòng 45.** Việc nền đã ở trên luồng riêng của nó rồi, nên hàm này chạy thẳng, không xếp vào hàng của câu chạy ngay.

### `ExecutionService.readAll`

```java 52
<T> T readAll(Graph graph, Function<LimitedGraphSession, T> work, Runnable alive);
```

## `RunningWork.java`

*Interface, 27 dòng, `execution/api/RunningWork.java`.*

Những việc đang chạy trên các đồ thị.

Màn hình Vận hành dùng giao diện này để liệt kê và dừng câu.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự).

### Khai báo

```java 7
public interface RunningWork {
```

### `RunningWork.Running`

- `background`: chạy ở nền, tức là một tác vụ
- `reads`: đã đọc bao nhiêu đỉnh và cạnh, con số có thể trễ một chút

```java 12
record Running(
        long id,
        String username,
        String space,
        String graph,
        String content,
        boolean background,
        LocalDateTime startedAt,
        long milliseconds,
        long reads) {}
```

- **Dòng 12.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 18.** `boolean background`: Để người quản trị biết đang nhìn một tác vụ nền hay một câu có người ngồi chờ.

### `RunningWork.list`

```java 24
List<Running> list();
```

### `RunningWork.stop`

```java 26
void stop(long id);
```

## `execution/session/package-info.java`

Những gì một câu đang chạy cầm trong tay: đồ thị đã đặt mức dùng, thời gian và số lần đọc còn lại, các luồng giúp việc, và hình đang vẽ dần.

```java 5
@NamedInterface("session")
package vn.graphplatform.execution.session;
```

- **Dòng 5.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `session`. Module khác khai `tên-module::session` thì mới được dùng.

## `DrawableGraph.java`

*Lớp, 119 dòng, `execution/session/DrawableGraph.java`.*

Một phần đồ thị đủ nhỏ để vẽ được. Cạnh vào hình thì hai đầu của nó cũng vào.

Kết quả truy vấn vẽ thành hình thì phải nhỏ. Lớp này gom đỉnh, cạnh và dừng ở 1000 đỉnh, 500 cạnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`GraphJson`](../graphdata/kieu.md#graphjsonjava), [`Vertex`](../graphdata/kieu.md#vertexjava).

### Khai báo

```java 17
public final class DrawableGraph {
    static final int VERTICES = 1000;
    public static final int EDGES = 500;
    /** Khi nối các đỉnh sẵn có, mỗi đỉnh chỉ xem từng này cạnh, để một đỉnh có cả triệu cạnh không làm chậm cả hình. */
    private static final int LOOK_AT = 200;

    private final GraphReadSession view;
    private final int limit;
    private final Map<Object, Vertex> vertices = new LinkedHashMap<>();
    private final Map<EdgeId, Edge> edges = new LinkedHashMap<>();
    private boolean truncated;

    /** @param limit số đỉnh tối đa */
    public DrawableGraph(GraphReadSession view, int limit) {
        this.view = view;
        this.limit = limit;
    }
```

- **Dòng 21.** `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 23.** `view`: [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava). Đọc một đồ thị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 25.** `vertices`: bảng tra từ khóa ra giá trị.
- **Dòng 31.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `DrawableGraph.add`

Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu.

*Ai gọi: [`GraphSearch.grown`](../ai/tra-loi.md#graphsearchgrown), [`DrawableGraph.addVertex`](#drawablegraphaddvertex), [`DrawableGraph.add`](#drawablegraphadd-2), [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2), [`ExploreService.expandVertex`](../query/hop-dong.md#exploreserviceexpandvertex-2), [`QueryAnswer.collect`](../query/hop-dong.md#queryanswercollect).*

```java 36
public boolean add(Vertex vertex) {
    if (vertices.containsKey(vertex.id())) {
        return true;
    }
    if (vertices.size() == limit) {
        return full();
    }
    vertices.put(vertex.id(), vertex);
    return true;
}
```

- **Dòng 40.** `if (vertices.size() == limit) {`: Đầy thì ghi nhớ "hình bị thiếu" để màn hình báo cho người xem.
- **Dòng 41.** [`DrawableGraph.full`](#drawablegraphfull): Ghi nhớ là hình còn thiếu.

### `DrawableGraph.addVertex`

Thêm đỉnh có ID này, nếu còn.

*Ai gọi: [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`TraversalResult.show`](../algorithm/may-duyet.md#traversalresultshow).*

```java 48
public boolean addVertex(Object id) {
    Vertex vertex = vertices.containsKey(id) ? null : view.vertex(id);
    return vertex == null || add(vertex);
}
```

- **Dòng 49.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 50.** [`DrawableGraph.add`](#drawablegraphadd): Trả về false nếu hình đã đầy, và nhớ lại là hình bị thiếu.

### `DrawableGraph.add (2)`

*Ai gọi: [`GraphSearch.connect`](../ai/tra-loi.md#graphsearchconnect), [`SurroundingsCollector.collectAround`](../ai/tra-loi.md#surroundingscollectorcollectaround), [`TraversalResult.show`](../algorithm/may-duyet.md#traversalresultshow), [`DrawableGraph.connect`](#drawablegraphconnect), [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2), [`ExploreService.addShareOfEachLabel`](../query/hop-dong.md#exploreserviceaddshareofeachlabel) và 2 chỗ khác.*

```java 53
public boolean add(Edge edge) {
    if (edges.containsKey(edge.id())) {
        return true;
    }
    if (edges.size() == EDGES) {
        return full();
    }
    Vertex source = view.vertex(edge.source());
    Vertex target = view.vertex(edge.target());
    // Câu có ghi thì cạnh trong kết quả có thể vừa bị chính câu đó xóa mất một đầu.
    if (source == null || target == null) {
        return true;
    }
    if (!add(source) || !add(target)) {
        return full();
    }
    edges.put(edge.id(), edge);
    return true;
}
```

- **Dòng 66.** `if (!add(source) || !add(target)) {`: Cạnh phải có đủ hai đầu mới vẽ được.

### `DrawableGraph.connect`

Đỉnh nào trong hình chưa có cạnh thì thêm những cạnh nối nó với các đỉnh khác trong hình, để hình không phải là các chấm rời rạc. Đỉnh đã có cạnh thì để nguyên, vì hình phải nói đúng điều câu truy vấn hỏi.

Câu `MATCH (a:nguoi) RETURN a` chỉ trả về đỉnh. Vẽ ra toàn chấm rời thì chẳng nói lên gì, nên thêm cạnh giữa các đỉnh đã có trong hình.

*Ai gọi: [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`TraversalResult.show`](../algorithm/may-duyet.md#traversalresultshow), [`QueryAnswer.finish`](../query/hop-dong.md#queryanswerfinish).*

```java 77
public void connect() {
    Set<Object> alone = new LinkedHashSet<>(vertices.keySet());
    edges.values().forEach(edge -> {
        alone.remove(edge.source());
        alone.remove(edge.target());
    });
    // Hai đỉnh cùng lẻ loi thì cạnh giữa chúng đã thấy từ chiều đi, không cần đọc lại từ chiều về.
    boolean both = alone.size() < vertices.size();
    for (Object vertex : alone) {
        boolean room =
                near(vertex, Direction.OUT).allMatch(edge -> !vertices.containsKey(edge.target()) || add(edge))
                        && (!both
                                || near(vertex, Direction.IN)
                                        .allMatch(edge -> !vertices.containsKey(edge.source()) || add(edge)));
        if (!room) {
            return;
        }
    }
}
```

- **Dòng 79.** `forEach` của `Iterable`: làm một việc với từng phần tử. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 84.** `boolean both = alone.size() < vertices.size();`: Mọi đỉnh đều lẻ loi thì chỉ cần xem chiều đi, mỗi cạnh sẽ gặp từ đầu nguồn của nó.
- **Dòng 85.** `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 87.** `allMatch` của `Stream`: có phải tất cả đều thỏa không. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `DrawableGraph.near`

*Ai gọi: [`DrawableGraph.connect`](#drawablegraphconnect).*

```java 97
private Stream<Edge> near(Object vertex, Direction direction) {
    return view.edges(vertex, direction, List.of()).limit(LOOK_AT);
}
```

- **Dòng 98.** `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu. [`GraphReadSession.edges`](../graphdata/hop-dong.md#graphreadsessionjava): Các cạnh gắn với một đỉnh. `of` của `List`: danh sách ghi sẵn, không sửa được.

### `DrawableGraph.show`

Dạng giao diện đọc được.

*Ai gọi: [`GraphSearch.part`](../ai/tra-loi.md#graphsearchpart), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`TraversalResult.show`](../algorithm/may-duyet.md#traversalresultshow), [`ExploreService.previewGraph`](../query/hop-dong.md#exploreservicepreviewgraph-2), [`ExploreService.expandVertex`](../query/hop-dong.md#exploreserviceexpandvertex-2), [`QueryAnswer.view`](../query/hop-dong.md#queryanswerview).*

```java 102
public Map<String, Object> show() {
    return Map.of(
            "graph_view",
            GraphJson.of(vertices.values(), edges.values()),
            "graph_truncated",
            truncated,
            "graph_node_limit",
            limit,
            "graph_edge_limit",
            EDGES);
}
```

- **Dòng 103.** `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `DrawableGraph.full`

Ghi nhớ là hình còn thiếu. Luôn trả về false, để dừng ngay việc đang duyệt.

*Ai gọi: [`DrawableGraph.add`](#drawablegraphadd), [`DrawableGraph.add`](#drawablegraphadd-2), [`ExploreService.addRemainingEdges`](../query/hop-dong.md#exploreserviceaddremainingedges).*

```java 115
public boolean full() {
    truncated = true;
    return false;
}
```

## `ExecutionBudget.java`

*Lớp, 164 dòng, `execution/session/ExecutionBudget.java`.*

Phần thời gian và số lần đọc mà một câu còn được dùng. Quá phần thì câu bị dừng bằng một lỗi đọc hiểu được.

"Tiền tiêu vặt" của một câu: bao nhiêu thời gian, bao nhiêu lần đọc. Mỗi lần đọc trừ một. Hết thì ném lỗi có câu chữ người dùng hiểu được.

Lớp này được gọi hàng triệu lần mỗi giây, nên nhiều chỗ viết hơi lạ để nhanh.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).
- Nhiều luồng cùng chạy: `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).

### Khai báo

```java 10
public final class ExecutionBudget {
    private static final int CHECK_EVERY = 256;

    /** Hạn chung từ lúc nhận câu, kể cả thời gian xếp hàng và các lần chạy lại trong giao dịch. */
    public static final class Deadline {
        private final Duration time;
        private final long end;

        public Deadline(Duration time) {
            this.time = time;
            this.end = System.nanoTime() + time.toNanos();
        }

        public long remainingNanos() {
            return Math.max(0, end - System.nanoTime());
        }

        public Duration remaining() {
            long left = remainingNanos();
            if (left == 0) {
                throw expired();
            }
            return Duration.ofNanos(left);
        }

        private RuntimeException expired() {
            return bad(
                    "Đã dừng vì chạy quá %d giây. Hãy thu hẹp điều kiện, hoặc chạy ở nền nếu có thể", time.toSeconds());
        }
    }

    private final Deadline deadline;
    private final Runnable alive;
    private long limit;
    /**
     * Chỉ luồng đang chạy câu được ghi, luồng khác chỉ xem. Ghi kiểu opaque thì họ thấy số mới mà không làm chậm vòng
     * lặp như volatile.
     */
    private final AtomicLong reads = new AtomicLong();

    private long steps;
    private volatile boolean stopped;
    /** Việc cần làm một lần khi câu chạy lâu hơn mức này. */
    private Runnable later;

    private long when;
    private int threads = 1;
```

- **Dòng 11.** `private static final int CHECK_EVERY = 256;`: Hỏi đồng hồ cũng tốn thời gian. Cứ 256 bước mới hỏi một lần.
- **Dòng 20.** Tính một mốc kết thúc bằng nanoTime. Các luồng hỗ trợ dùng chung mốc này.
- **Dòng 24.** Tính thời gian còn lại bằng hiệu hai giá trị từ cùng một đồng hồ.
- **Dòng 42.** `private final Runnable alive;`: Bên ngoài nhét vào một việc để hỏi "còn được chạy không". Tác vụ nền bị hủy thì chính việc này ném lỗi ra.
- **Dòng 48.** `private final AtomicLong reads = new AtomicLong();`: Dùng `AtomicLong` không phải để cộng an toàn, mà để luồng khác **nhìn thấy** con số trên màn hình theo dõi.
- **Dòng 51.** `private volatile boolean stopped;`: Quản trị bấm "Dừng" từ một luồng khác. `volatile` bảo đảm luồng đang chạy câu thấy được thay đổi đó. `volatile`: một luồng đổi thì luồng khác thấy ngay.

### `ExecutionBudget (tạo)`

- `alive`: được gọi đều đặn khi câu đang chạy; ném lỗi ra thì câu dừng

*Ai gọi: [`ExecutionEngine.readAll`](chay.md#executionenginereadall), [`ExecutionEngine.limited`](chay.md#executionenginelimited). Kiểm thử gọi thẳng: `ParallelExecutorTest`, `ParallelQueryTest`, `Lab`.*

```java 59
public ExecutionBudget(Duration time, long limit, Runnable alive) {
    this(new Deadline(time), limit, alive);
}
```

- **Dòng 60.** Tạo hạn mới cho phiên độc lập.

### `ExecutionBudget.helper`

Phần của một luồng giúp việc: cùng hạn giờ, nhưng đếm số lần đọc riêng.

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 70
ExecutionBudget helper(Runnable alive) {
    return new ExecutionBudget(deadline, 0, alive);
}
```

- **Dòng 71.** Luồng hỗ trợ nhận cùng hạn. Hạn mức đọc được phân riêng.

### `ExecutionBudget.allow`

Cho đọc thêm chừng này lần nữa.

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 75
void allow(long more) {
    limit = more > Long.MAX_VALUE - reads() ? Long.MAX_VALUE : reads() + more;
}
```

- **Dòng 76.** Cộng thẳng thì có thể tràn thành số âm. So kiểu trừ này tránh được.

### `ExecutionBudget.left`

Còn được đọc bao nhiêu lần.

*Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle), [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 80
long left() {
    return limit - reads();
}
```

### `ExecutionBudget.add`

Tính những lần đọc mà luồng khác đã làm thay. Bên gọi đã xem còn đủ chỗ chưa.

*Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle).*

```java 85
void add(long more) {
    reads.setOpaque(reads.getPlain() + more);
}
```

- **Dòng 86.** `reads.setOpaque(reads.getPlain() + more);`: Chỉ một luồng ghi nên không cần phép cộng nguyên khối. `Opaque` là mức yếu hơn `volatile`: luồng khác rồi sẽ thấy, không cần thấy ngay.

### `ExecutionBudget.later`

Câu chạy lâu hơn `wait` kể từ bây giờ thì làm `work` một lần, ngay trên luồng đang chạy câu. Null là thôi.

*Ai gọi: [`ParallelExecutor`](#parallelexecutor-tạo), [`ParallelExecutor.close`](#parallelexecutorclose).*

```java 93
void later(Duration wait, Runnable work) {
    when = System.nanoTime() + wait.toNanos();
    later = work;
}
```

### `ExecutionBudget.read`

Tính một lần đọc hoặc ghi một đỉnh, một cạnh.

*Ai gọi: [`LimitedGraphSession.editor`](#limitedgraphsessioneditor), [`LimitedGraphSession.vertex`](#limitedgraphsessionvertex), [`LimitedGraphSession.edge`](#limitedgraphsessionedge), [`LimitedGraphSession.edges`](#limitedgraphsessionedges), [`LimitedGraphSession.vertices`](#limitedgraphsessionvertices), [`LimitedGraphSession.edges`](#limitedgraphsessionedges-2) và 3 chỗ khác. Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 99
public void read() {
    long now = reads.getPlain() + 1;
    reads.setOpaque(now);
    if (now > limit) {
        throw bad(
                "Đã dừng vì phải đọc hơn %d đỉnh và cạnh. Hãy thu hẹp điều kiện, giảm số bước hoặc số kết quả",
                limit);
    }
    step();
}
```

- **Dòng 102.** `if (now > limit) {`: Kiểm số lần đọc **mỗi lần**, vì so hai số thì gần như không tốn gì.
- **Dòng 107.** `step();`: Rồi mới tính vào việc hỏi đồng hồ.

### `ExecutionBudget.step`

Tính một bước không đọc gì, để vòng lặp trong bộ nhớ cũng dừng được khi hết giờ.

*Ai gọi: [`GraphWalker.step`](../algorithm/may-duyet.md#graphwalkerstep), [`SimilarSearch.best`](../algorithm/giong-nhau.md#similarsearchbest), [`ExecutionBudget.read`](#executionbudgetread), [`LimitedGraphSession.count`](#limitedgraphsessioncount), [`Evaluator.value`](../query/gia-tri.md#evaluatorvalue), [`Evaluator.plain`](../query/gia-tri.md#evaluatorplain) và 5 chỗ khác.*

```java 111
public void step() {
    if (++steps % CHECK_EVERY == 0) {
        check();
    }
}
```

- **Dòng 112.** `if (++steps % CHECK_EVERY == 0) {`: `%` là phép chia lấy dư. Cứ 256 lần thì dư bằng 0 một lần.
- **Dòng 113.** [`ExecutionBudget.check`](#executionbudgetcheck): Xem câu còn được chạy tiếp không, không thì ném lỗi.

### `ExecutionBudget.checkTime`

Câu ngắn có thể chưa gọi kiểm tra định kỳ lần nào. Kiểm tra lại ở cuối câu để không trả kết quả quá hạn.

```java 118
public void checkTime() {
    if (stopped || deadline.remainingNanos() == 0) {
        throw timeout();
    }
}
```

### `ExecutionBudget.check`

Xem câu còn được chạy tiếp không, không thì ném lỗi.

*Ai gọi: [`ExecutionBudget.step`](#executionbudgetstep), [`ParallelExecutor.takeFirst`](#parallelexecutortakefirst).*

```java 125
void check() {
    checkTime();
    alive.run();
    if (later != null && System.nanoTime() - when >= 0) {
        Runnable work = later;
        later = null;
        work.run();
    }
}
```

- **Dòng 126.** Kiểm tra yêu cầu dừng và thời gian trước khi hỏi trạng thái tác vụ.
- **Dòng 127.** `alive.run();`: Tác vụ bị hủy thì dòng này ném lỗi, và câu dừng ngay tại đây.
- **Dòng 128.** Dùng hiệu thời gian để so sánh cả khi giá trị nanoTime quay vòng.
- **Dòng 130.** `later = null;`: Đặt null **trước** khi làm, để việc đó chỉ được làm một lần dù bên trong nó có gọi lại `check`.

### `ExecutionBudget.stop`

Người khác yêu cầu dừng. Câu dừng ở bước kế tiếp.

*Ai gọi: [`RunningWorkRegistry.stop`](chay.md#runningworkregistrystop). Kiểm thử gọi thẳng: `ParallelQueryTest`.*

```java 136
public void stop() {
    stopped = true;
}
```

### `ExecutionBudget.timeout`

Lỗi báo khi câu bị ngắt giữa chừng, thường là vì chạy quá lâu. Việc nền bị hủy thì chính `alive` ném lỗi của nó ra.

*Ai gọi: [`ExecutionBudget.check`](#executionbudgetcheck), [`ParallelExecutor.takeFirst`](#parallelexecutortakefirst), [`GremlinEngine.explain`](../query/gremlin.md#gremlinengineexplain).*

```java 144
public RuntimeException timeout() {
    alive.run();
    if (stopped) {
        return conflict("Quản trị hệ thống đã dừng câu này");
    }
    return deadline.expired();
}
```

- **Dòng 147.** `return conflict("Quản trị hệ thống đã dừng câu này");`: Phân biệt rõ hai lý do. Người dùng cần biết là bị dừng hay là câu quá nặng.

### `ExecutionBudget.reads`

*Ai gọi: [`RunningWorkRegistry.Entry.view`](chay.md#runningworkregistryentryview), [`ExecutionBudget.allow`](#executionbudgetallow), [`ExecutionBudget.left`](#executionbudgetleft), [`ParallelExecutor.help`](#parallelexecutorhelp), [`QueryJournal.Cost.of`](../query/hop-dong.md#queryjournalcostof), [`ProfileMeter.change`](../query/ke-hoach.md#profilemeterchange). Kiểm thử gọi thẳng: `ParallelExecutorTest`, `ParallelQueryTest`, `Lab`.*

```java 152
public long reads() {
    return reads.getOpaque();
}
```

### `ExecutionBudget.threads`

Câu đã chạy trên nhiều nhất bao nhiêu luồng.

*Ai gọi: [`QueryAnswer.view`](../query/hop-dong.md#queryanswerview). Kiểm thử gọi thẳng: `ParallelExecutorTest`, `Lab`.*

```java 157
public int threads() {
    return threads;
}
```

### `ExecutionBudget.threads (2)`

*Ai gọi: [`ParallelExecutor.close`](#parallelexecutorclose).*

```java 161
void threads(int used) {
    threads = Math.max(threads, used);
}
```

- **Dòng 162.** `max` của `Math`: lấy số lớn hơn.

### `ExecutionBudget.ExecutionBudget`

```java 63
public ExecutionBudget(Deadline deadline, long limit, Runnable alive) {
    this.deadline = deadline;
    this.limit = limit;
    this.alive = alive;
}
```

## `HelperThreads.java`

*Interface, 33 dòng, `execution/session/HelperThreads.java`.*

Những luồng rảnh có thể giúp một câu chạy nhanh hơn. Cả máy chủ dùng chung, nên lúc đông việc thì có thể không mượn được luồng nào.

**Mượn từ thư viện**

- Ngày giờ: `Duration` (một khoảng thời gian).

### Khai báo

```java 9
public interface HelperThreads {
    /** Không có ai giúp: câu chạy trên một luồng. */
    HelperThreads NONE = new HelperThreads() {
        @Override
        public int most() {
            return 0;
        }

        @Override
        public boolean run(Runnable work) {
            return false;
        }
    };
```

- **Dòng 11.** `HelperThreads NONE = new HelperThreads() {`: Dùng khi chạy thử hoặc khi tắt việc chia luồng. `HelperThreads NONE = new HelperThreads() {`: Một bản cài đặt viết ngay tại chỗ, không đặt tên lớp. Nhờ nó, nơi gọi không phải kiểm `null`.

### `HelperThreads.patience`

Câu chạy lâu hơn thế này mới đáng gọi thêm luồng. Câu nhanh mà gọi thì chỉ chậm đi.

*Ai gọi: [`ParallelExecutor`](#parallelexecutor-tạo), [`ParallelExecutor.close`](#parallelexecutorclose).*

```java 24
default Duration patience() {
    return Duration.ofMillis(2);
}
```

- **Dòng 25.** `Duration.ofMillis(2)`: Câu nhỏ xong trong nửa mili giây. Gọi thêm luồng cho nó thì công gọi còn lớn hơn công làm.

### `HelperThreads.most`

```java 29
int most();
```

### `HelperThreads.run`

```java 32
boolean run(Runnable work);
```

- **Dòng 32.** `boolean run(Runnable work);`: Không bao giờ chờ. Không có người rảnh thì trả về false, câu cứ chạy một mình.

## `LimitedGraphSession.java`

*Lớp, 337 dòng, `execution/session/LimitedGraphSession.java`.*

Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.

Đồ thị nhìn qua một lớp kính có đồng hồ đếm. Mỗi hàm gọi sang [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava) và trừ vào [`ExecutionBudget`](#executionbudgetjava). Mẫu thiết kế: *Decorator*.

Câu truy vấn và thuật toán chỉ nhận được lớp này, không nhận được phiên gốc, nên **không thể** quên tính tiền.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Objects` (so sánh, kiểm null an toàn), `Optional` (có thể có, có thể không, thay cho trả về null), `UUID` (mã ngẫu nhiên không trùng).
- Nhiều luồng cùng chạy: `AtomicLong` (số đếm lớn nhiều luồng tăng an toàn).
- Hàm truyền như giá trị: `Function` (một vào, một ra), `ToLongFunction` (một vào, số nguyên lớn ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava), [`GraphWriteSession`](../graphdata/hop-dong.md#graphwritesessionjava), [`ResultPart`](../graphdata/hop-dong.md#resultpartjava), [`Condition`](../graphdata/kieu.md#conditionjava), [`Direction`](../graphdata/kieu.md#directionjava), [`Edge`](../graphdata/kieu.md#edgejava), [`EdgeId`](../graphdata/kieu.md#edgeidjava), [`Element`](../graphdata/kieu.md#elementjava), [`Operator`](../graphdata/kieu.md#operatorjava), [`ResultSlice`](../graphdata/kieu.md#resultslicejava), [`Search`](../graphdata/kieu.md#searchjava), [`SearchEstimate`](../graphdata/kieu.md#searchestimatejava), [`Vertex`](../graphdata/kieu.md#vertexjava), [`Label`](../schema/kieu.md#labeljava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`PropertyKey.DataType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 33
public final class LimitedGraphSession {
    /** Chia việc đếm một loại thành nhiều nhất chừng này khúc. */
    private static final int COUNTS = 64;

    private final GraphReadSession view;
    private final ExecutionBudget executionBudget;
    private final int results;
    private final HelperThreads helperThreads;
```

- **Dòng 35.** `private static final int COUNTS = 64;`: Chia nhiều khúc hơn số luồng để luồng nào nhanh thì làm nhiều khúc hơn.
- **Dòng 37.** `view`: [`GraphReadSession`](../graphdata/hop-dong.md#graphreadsessionjava). Đọc một đồ thị.
- **Dòng 38.** `executionBudget`: [`ExecutionBudget`](#executionbudgetjava). Phần thời gian và số lần đọc mà một câu còn được dùng.
- **Dòng 40.** `helperThreads`: [`HelperThreads`](#helperthreadsjava). Những luồng rảnh có thể giúp một câu chạy nhanh hơn.

### `LimitedGraphSession (tạo)`

*Ai gọi: [`LimitedGraphSession.with`](#limitedgraphsessionwith).*

```java 42
public LimitedGraphSession(GraphReadSession view, ExecutionBudget executionBudget, int results) {
    this(view, executionBudget, results, HelperThreads.NONE);
}
```

### `LimitedGraphSession.helped`

Có thể có luồng khác giúp không. Đang ghi thì không, vì một giao dịch chỉ dùng được trên một luồng.

*Ai gọi: [`LimitedGraphSession.count`](#limitedgraphsessioncount), [`QueryPipeline.of`](../query/chay.md#querypipelineof).*

```java 56
public boolean helped() {
    return helperThreads.most() > 0 && !writing();
}
```

- **Dòng 57.** `return helperThreads.most() > 0 && !writing();`: Đang ghi thì không nhờ ai được: một giao dịch RocksDB chỉ dùng trên một luồng.

### `LimitedGraphSession.crew`

Lập một tổ luồng để làm nhanh hơn. Mỗi lúc một câu chỉ có một tổ, và phải đóng tổ trước khi đọc xong đồ thị.

- `worker`: dựng đồ nghề cho một luồng giúp việc, từ phần đọc dữ liệu của riêng nó

*Ai gọi: [`LimitedGraphSession.count`](#limitedgraphsessioncount), [`QueryPipeline.hire`](../query/chay.md#querypipelinehire). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 65
public <T, R> ParallelExecutor<T, R> crew(
        Function<LimitedGraphSession, ParallelExecutor.Worker<T, R>> worker, ParallelExecutor.Lead<T, R> lead) {
    return new ParallelExecutor<>(this, helperThreads, worker, lead);
}
```

- **Dòng 66.** Không đưa một người thợ, mà đưa **cách tạo ra người thợ**. Mỗi luồng tự tạo bộ đồ nghề của riêng nó.

### `LimitedGraphSession.with`

Cùng dữ liệu, nhưng tính vào phần khác.

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 71
LimitedGraphSession with(ExecutionBudget other) {
    return new LimitedGraphSession(view, other, results);
}
```

### `LimitedGraphSession.schema`

*Ai gọi: [`GraphSearch.knows`](../ai/tra-loi.md#graphsearchknows), [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`GraphSearch.mentioned`](../ai/tra-loi.md#graphsearchmentioned), [`GraphSearch.part`](../ai/tra-loi.md#graphsearchpart), [`SurroundingsCollector`](../ai/tra-loi.md#surroundingscollector-tạo), [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread) và 40 chỗ khác.*

```java 75
public Schema schema() {
    return view.schema();
}
```

- **Dòng 76.** [`GraphReadSession.schema`](../graphdata/hop-dong.md#graphreadsessionjava): Phần schema người đang đọc được biết.

### `LimitedGraphSession.whole`

Người đang đọc có xem được mọi loại không.

*Ai gọi: [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind), [`TypedGraph.load`](../algorithm/giong-nhau.md#typedgraphload).*

```java 80
public boolean whole() {
    return view.whole();
}
```

- **Dòng 81.** [`GraphReadSession.whole`](../graphdata/hop-dong.md#graphreadsessionjava): Người đang đọc có xem được mọi loại không.

### `LimitedGraphSession.budget`

*Ai gọi: [`GraphWalker.step`](../algorithm/may-duyet.md#graphwalkerstep), [`SimilarSearch.best`](../algorithm/giong-nhau.md#similarsearchbest), [`ParallelExecutor`](#parallelexecutor-tạo), [`ParallelExecutor.settle`](#parallelexecutorsettle), [`ParallelExecutor.takeFirst`](#parallelexecutortakefirst), [`ParallelExecutor.close`](#parallelexecutorclose) và 12 chỗ khác. Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 84
public ExecutionBudget budget() {
    return executionBudget;
}
```

### `LimitedGraphSession.results`

Số kết quả tối đa được trả về.

*Ai gọi: [`GraphWalker.results`](../algorithm/may-duyet.md#graphwalkerresults), [`QueryAnswer`](../query/hop-dong.md#queryanswer-tạo), [`QueryPipeline.of`](../query/chay.md#querypipelineof).*

```java 89
public int results() {
    return results;
}
```

### `LimitedGraphSession.picture`

Hình trống, để thêm dần đỉnh và cạnh.

*Ai gọi: [`GraphSearch.grown`](../ai/tra-loi.md#graphsearchgrown), [`AlgorithmService.rows`](../algorithm/dich-vu.md#algorithmservicerows), [`TraversalResult.show`](../algorithm/may-duyet.md#traversalresultshow), [`QueryAnswer`](../query/hop-dong.md#queryanswer-tạo).*

```java 94
public DrawableGraph picture() {
    return new DrawableGraph(view, DrawableGraph.VERTICES);
}
```

### `LimitedGraphSession.writing`

*Ai gọi: [`LimitedGraphSession.helped`](#limitedgraphsessionhelped), [`LimitedGraphSession.current`](#limitedgraphsessioncurrent), [`LimitedGraphSession.current`](#limitedgraphsessioncurrent-2), [`GremlinEngine.send`](../query/gremlin.md#gremlinenginesend-2), [`GremlinGraph.steady`](../query/gremlin.md#gremlingraphsteady), [`GremlinVertex.neighbours`](../query/gremlin.md#gremlinvertexneighbours).*

```java 98
public boolean writing() {
    return view instanceof GraphWriteSession;
}
```

### `LimitedGraphSession.editor`

Để ghi. Nếu đang chỉ đọc thì câu được chạy lại từ đầu trong một giao dịch ghi.

*Ai gọi: [`LimitedGraphSession.removeVertex`](#limitedgraphsessionremovevertex), [`Interpreter.run`](../query/chay.md#interpreterrun-2), [`WriteClauses.addVertex`](../query/chay.md#writeclausesaddvertex), [`WriteClauses.addEdge`](../query/chay.md#writeclausesaddedge), [`WriteClauses.hold`](../query/chay.md#writeclauseshold), [`WriteClauses.update`](../query/chay.md#writeclausesupdate) và 8 chỗ khác.*

```java 103
public GraphWriteSession editor() {
    if (!(view instanceof GraphWriteSession editor)) {
        throw new WriteNeeded();
    }
    executionBudget.read();
    editor.completeLater();
    return editor;
}
```

- **Dòng 104.** `if (!(view instanceof GraphWriteSession editor)) {`: Đang ở lần chạy chỉ đọc mà câu muốn ghi. Ném ra để làm lại trong giao dịch ghi. Biến `editor` dùng được ở các dòng sau vì nếu không khớp kiểu thì đã thoát rồi. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 107.** [`ExecutionBudget.read`](#executionbudgetread): Tính một lần đọc hoặc ghi một đỉnh, một cạnh.
- **Dòng 108.** `editor.completeLater();`: Câu truy vấn tạo đỉnh rồi mới gán thuộc tính, nên hoãn việc kiểm tới cuối.

### `LimitedGraphSession.vertex`

*Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`AlgorithmParameters.vertices`](../algorithm/dich-vu.md#algorithmparametersvertices), [`GraphWalker.vertex`](../algorithm/may-duyet.md#graphwalkervertex), [`LimitedGraphSession.current`](#limitedgraphsessioncurrent), [`LimitedGraphSession.find`](#limitedgraphsessionfind) và 3 chỗ khác.*

```java 112
public Vertex vertex(Object id) {
    executionBudget.read();
    return view.vertex(id);
}
```

- **Dòng 114.** [`GraphReadSession.vertex`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh có ID này, hoặc null.

### `LimitedGraphSession.edge`

*Ai gọi: [`LimitedGraphSession.current`](#limitedgraphsessioncurrent-2), [`StartFinder.findEdgesById`](../query/tim-mau.md#startfinderfindedgesbyid), [`GremlinGraph.edges`](../query/gremlin.md#gremlingraphedges).*

```java 117
public Edge edge(EdgeId id) {
    executionBudget.read();
    return view.edge(id);
}
```

- **Dòng 119.** [`GraphReadSession.edge`](../graphdata/hop-dong.md#graphreadsessionjava): Cạnh có ID này, hoặc null.

### `LimitedGraphSession.current`

Bản mới nhất của đỉnh này. Câu có ghi thì bước khác có thể vừa sửa nó, nên phải đọc lại; đỉnh đã bị xóa thì vẫn trả về bản cũ.

Câu `MATCH (a) SET a.x = 1 RETURN a`: biến `a` lấy từ bước đầu, tới lúc trả về đã cũ. Hàm này lấy lại bản mới. Khi chỉ đọc thì bản cũ chính là bản mới, không đọc lại.

*Ai gọi: [`Node.read`](../query/gia-tri.md#noderead), [`GremlinVertex.data`](../query/gremlin.md#gremlinvertexdata).*

```java 126
public Vertex current(Vertex known) {
    Vertex now = writing() ? vertex(known.id()) : null;
    return now != null ? now : known;
}
```

### `LimitedGraphSession.current (2)`

Như `current()`, với cạnh.

Câu `MATCH (a) SET a.x = 1 RETURN a`: biến `a` lấy từ bước đầu, tới lúc trả về đã cũ. Hàm này lấy lại bản mới. Khi chỉ đọc thì bản cũ chính là bản mới, không đọc lại.

*Ai gọi: [`Relationship.read`](../query/gia-tri.md#relationshipread), [`GremlinEdge.data`](../query/gremlin.md#gremlinedgedata).*

```java 132
public Edge current(Edge known) {
    Edge now = writing() ? edge(known.id()) : null;
    return now != null ? now : known;
}
```

### `LimitedGraphSession.removeVertex`

Xóa đỉnh cùng mọi cạnh của nó, trả về số cạnh. Đếm cạnh trước, để đỉnh có quá nhiều cạnh bị chặn bởi giới hạn.

*Ai gọi: [`WriteClauses.removeVertex`](../query/chay.md#writeclausesremovevertex), [`GremlinVertex.remove`](../query/gremlin.md#gremlinvertexremove).*

```java 140
public long removeVertex(Object id) {
    long edges = edges(id, Direction.OUT, List.of()).count()
            + edges(id, Direction.IN, List.of())
                    .filter(edge -> !edge.source().equals(id))
                    .count();
    editor().removeVertex(id);
    return edges;
}
```

- **Dòng 141.** `count` của `Stream`: đếm.
- **Dòng 143.** `.filter(edge -> !edge.source().equals(id))`: Cạnh nối đỉnh với chính nó đã đếm ở chiều ra, đừng đếm lần nữa. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 145.** [`GraphWriteSession.removeVertex`](../graphdata/hop-dong.md#graphwritesessionjava): Xóa đỉnh cùng mọi cạnh của nó. [`LimitedGraphSession.editor`](#limitedgraphsessioneditor): Để ghi.

### `LimitedGraphSession.find`

Tìm theo ID người dùng viết trong câu.

*Ai gọi: [`AlgorithmService.ofLabel`](../algorithm/dich-vu.md#algorithmserviceoflabel), [`AlgorithmService.cells`](../algorithm/dich-vu.md#algorithmservicecells), [`AlgorithmService.name`](../algorithm/dich-vu.md#algorithmservicename), [`SimilarService.find`](../algorithm/dich-vu.md#similarservicefind), [`StartVertices.id`](../algorithm/dich-vu.md#startverticesid), [`AlgorithmParameters.id`](../algorithm/dich-vu.md#algorithmparametersid) và 6 chỗ khác.*

```java 150
public Optional<Vertex> find(Object id) {
    return meanings(id).map(this::vertex).filter(Objects::nonNull).findFirst();
}
```

- **Dòng 151.** Thử lần lượt các cách hiểu. `Stream` lười nên tìm thấy rồi thì không thử tiếp. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `map` của `Stream`: đổi từng phần tử thành thứ khác. `nonNull` của `Objects`: khác null. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `LimitedGraphSession.meanings`

Những ID mà người dùng có thể muốn nói tới. Chữ có thể là ID chữ, nhưng cũng có thể là UUID hoặc số viết dưới dạng chữ.

Người dùng gõ `"123"`. Đó là chữ "123" hay số 123? Không biết được, nên thử cả hai.

*Ai gọi: [`AlgorithmService.cells`](../algorithm/dich-vu.md#algorithmservicecells), [`InMemoryGraph.find`](../algorithm/may-toan-do-thi.md#inmemorygraphfind), [`LimitedGraphSession.find`](#limitedgraphsessionfind).*

```java 158
public static Stream<Object> meanings(Object id) {
    return switch (id) {
        case String text ->
            Stream.of(
                            Optional.<Object>of(text),
                            uuid(text).map(Object.class::cast),
                            number(text).map(Object.class::cast))
                    .flatMap(Optional::stream);
        case Byte _, Short _, Integer _, Long _ -> Stream.of(((Number) id).longValue());
        case UUID uuid -> Stream.of(uuid);
        case null, default -> Stream.empty();
    };
}
```

- **Dòng 159.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 161.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 162.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 163.** `map` của `Optional`: có thì đổi thành thứ khác, không có thì vẫn là không có. `cast` của `Class`: coi đối tượng là kiểu này.
- **Dòng 165.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. `stream` của `Optional`: dòng phần tử có một hoặc không có phần tử nào.
- **Dòng 166.** `case Byte _, Short _, Integer _, Long _ ->`: Dấu `_` nghĩa là "đúng kiểu này nhưng tôi không cần tên biến".
- **Dòng 168.** `case null, default -> Stream.empty();`: `switch` thường gặp null thì ném lỗi. Viết `case null` là tự xử lý.

### `LimitedGraphSession.edges`

*Ai gọi: [`GraphSearch.connect`](../ai/tra-loi.md#graphsearchconnect), [`SurroundingsCollector.readEdges`](../ai/tra-loi.md#surroundingscollectorreadedges), [`GraphWalker.read`](../algorithm/may-duyet.md#graphwalkerread), [`VertexProfile.read`](../algorithm/giong-nhau.md#vertexprofileread), [`VertexProfile.others`](../algorithm/giong-nhau.md#vertexprofileothers), [`LimitedGraphSession.removeVertex`](#limitedgraphsessionremovevertex) và 4 chỗ khác.*

```java 172
public Stream<Edge> edges(Object vertex, Direction direction, List<String> labels) {
    return view.edges(vertex, direction, labels).peek(edge -> executionBudget.read());
}
```

- **Dòng 173.** Mỗi cạnh đi qua là trừ một. `peek` của `Stream`: nhìn từng phần tử đi qua mà không đổi nó.

### `LimitedGraphSession.vertices`

*Ai gọi: [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`AlgorithmParameters.search`](../algorithm/dich-vu.md#algorithmparameterssearch), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`GraphLoader.loadVertices`](../algorithm/may-toan-do-thi.md#graphloaderloadvertices), [`CypherSchemaCheck.belongs`](../query/cu-phap.md#cypherschemacheckbelongs) và 7 chỗ khác.*

```java 176
public Stream<Vertex> vertices(Search search) {
    return view.vertices(search, executionBudget::read);
}
```

### `LimitedGraphSession.edges (2)`

*Ai gọi: [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`TypedGraph.edges`](../algorithm/giong-nhau.md#typedgraphedges), [`GraphLoader.loadEdges`](../algorithm/may-toan-do-thi.md#graphloaderloadedges), [`SearchSplitter.edgesAt`](../query/tim-mau.md#searchsplitteredgesat), [`StartFinder.findEdge`](../query/tim-mau.md#startfinderfindedge), [`GremlinGraph.searchEdges`](../query/gremlin.md#gremlingraphsearchedges).*

```java 180
public Stream<Edge> edges(Search search) {
    return view.edges(search, executionBudget::read);
}
```

### `LimitedGraphSession.vertexParts`

Chia việc tìm đỉnh thành nhiều khúc. Xem `GraphReadSession.vertexParts`.

*Ai gọi: [`SearchSplitter.splitReading`](../query/tim-mau.md#searchsplittersplitreading).*

```java 185
public List<ResultPart<Vertex>> vertexParts(Search search, int most) {
    return view.vertexParts(search, most);
}
```

- **Dòng 186.** [`GraphReadSession.vertexParts`](../graphdata/hop-dong.md#graphreadsessionjava): Chia việc tìm đỉnh thành nhiều khúc để nhiều luồng cùng đọc.

### `LimitedGraphSession.edgeParts`

Như `vertexParts`, với cạnh.

*Ai gọi: [`SearchSplitter.splitReading`](../query/tim-mau.md#searchsplittersplitreading).*

```java 190
public List<ResultPart<Edge>> edgeParts(Search search, int most) {
    return view.edgeParts(search, most);
}
```

- **Dòng 191.** [`GraphReadSession.edgeParts`](../graphdata/hop-dong.md#graphreadsessionjava): Như `vertexParts`, với cạnh.

### `LimitedGraphSession.edgeParts (2)`

Chia việc đọc các cạnh của một đỉnh. Xem Direction, List, EdgeId, int).

*Ai gọi: [`SearchSplitter.splitRemaining`](../query/tim-mau.md#searchsplittersplitremaining).*

```java 198
public List<ResultPart<Edge>> edgeParts(
        Object vertex, Direction direction, List<String> labels, EdgeId after, int most) {
    return view.edgeParts(vertex, direction, labels, after, most);
}
```

- **Dòng 200.** [`GraphReadSession.edgeParts`](../graphdata/hop-dong.md#graphreadsessionjava): Chia những cạnh của một đỉnh, dành cho đỉnh có rất nhiều cạnh.

### `LimitedGraphSession.open`

*Ai gọi: [`EdgeWalker.edgesFrom`](../query/tim-mau.md#edgewalkeredgesfrom), [`SearchSplitter.resume`](../query/tim-mau.md#searchsplitterresume), [`SearchSplitter.verticesAt`](../query/tim-mau.md#searchsplitterverticesat), [`SearchSplitter.edgesAt`](../query/tim-mau.md#searchsplitteredgesat).*

```java 203
public <T> Stream<T> open(ResultPart<T> resultPart) {
    return resultPart.open(executionBudget::read);
}
```

### `LimitedGraphSession.vertices (2)`

Một phần của kết quả tìm kiếm. Xem String, long, Runnable).

*Ai gọi: [`ExploreService.browseVertices`](../query/hop-dong.md#exploreservicebrowsevertices).*

```java 208
public ResultSlice<Vertex> vertices(Search search, String after, long limit) {
    return view.vertices(search, after, limit, executionBudget::read);
}
```

- **Dòng 209.** [`GraphReadSession.vertices`](../graphdata/hop-dong.md#graphreadsessionjava): Một phần của kết quả tìm kiếm, để đi hết một kết quả lớn qua nhiều lần đọc.

### `LimitedGraphSession.estimate`

Như `GraphReadSession.estimate`. Không tính vào số lần đọc vì không đọc nội dung.

*Ai gọi: [`AccessPathEstimator.pathIn`](../query/ke-hoach.md#accesspathestimatorpathin), [`LabelSizes.count`](../query/ke-hoach.md#labelsizescount), [`NameSearch.mentioned`](../query/lich-su.md#namesearchmentioned).*

```java 213
public SearchEstimate estimate(Label label, List<Condition> conditions) {
    return view.estimate(label, conditions);
}
```

- **Dòng 214.** [`GraphReadSession.estimate`](../graphdata/hop-dong.md#graphreadsessionjava): Ước lượng việc tìm đỉnh hoặc cạnh của một loại theo những điều kiện này.

### `LimitedGraphSession.matches`

*Ai gọi: [`GraphWalker.matches`](../algorithm/may-duyet.md#graphwalkermatches), [`Evaluator.call`](../query/gia-tri.md#evaluatorcall).*

```java 217
public boolean matches(Element element, Condition condition) {
    return view.matches(element, List.of(condition));
}
```

- **Dòng 218.** [`GraphReadSession.matches`](../graphdata/hop-dong.md#graphreadsessionjava): Đỉnh hoặc cạnh này có thỏa mọi điều kiện không.

### `LimitedGraphSession.countVertices`

Số đỉnh của các loại này, rỗng là mọi loại. Không tính vào số lần đọc vì không đọc nội dung.

*Ai gọi: [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`TypedGraph.load`](../algorithm/giong-nhau.md#typedgraphload), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`AlgorithmRun.load`](../algorithm/may-toan-do-thi.md#algorithmrunload), [`LabelCounts.countVertices`](../algorithm/duong-di-va-cau-truc.md#labelcountscountvertices), [`Interpreter.countNow`](../query/chay.md#interpretercountnow) và 1 chỗ khác.*

```java 222
public long countVertices(List<String> labels) {
    Schema schema = schema();
    return count(
            labels.isEmpty()
                    ? schema.vertexLabels().stream()
                    : labels.stream().distinct().map(schema::vertexLabel));
}
```

- **Dòng 226.** `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. [`Schema.vertexLabels`](../schema/kieu.md#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa.
- **Dòng 227.** `distinct` của `Stream`: bỏ phần tử trùng.

### `LimitedGraphSession.countEdges`

Như `countVertices`, với cạnh.

*Ai gọi: [`TypedGraph.load`](../algorithm/giong-nhau.md#typedgraphload), [`TypedGraph.edges`](../algorithm/giong-nhau.md#typedgraphedges), [`AlgorithmRun.load`](../algorithm/may-toan-do-thi.md#algorithmrunload), [`LabelCounts.countEdges`](../algorithm/duong-di-va-cau-truc.md#labelcountscountedges), [`Interpreter.countNow`](../query/chay.md#interpretercountnow), [`LabelCountStep.processNextStart`](../query/gremlin.md#labelcountstepprocessnextstart).*

```java 231
public long countEdges(List<String> labels) {
    Schema schema = schema();
    return count(
            labels.isEmpty()
                    ? schema.edgeLabels().stream()
                    : labels.stream()
                            .map(schema::edgeLabel)
                            .flatMap(label -> schema.family(label).stream())
                            .distinct());
}
```

- **Dòng 235.** [`Schema.edgeLabels`](../schema/kieu.md#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.
- **Dòng 238.** [`Schema.family`](../schema/kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `LimitedGraphSession.count`

*Ai gọi: [`LimitedGraphSession.countVertices`](#limitedgraphsessioncountvertices), [`LimitedGraphSession.countEdges`](#limitedgraphsessioncountedges).*

```java 242
private long count(Stream<? extends Label> labels) {
    AtomicLong total = new AtomicLong();
    List<ToLongFunction<Runnable>> parts = labels.flatMap(
                    label -> view.countParts(label, helped() ? COUNTS : 1).stream())
            .toList();
    try (ParallelExecutor<ToLongFunction<Runnable>, Long> parallelExecutor =
            crew(one -> (part, desk) -> part.applyAsLong(one.executionBudget::step), new ParallelExecutor.Lead<>() {
                @Override
                public boolean work(
                        ToLongFunction<Runnable> part, ParallelExecutor.Desk<ToLongFunction<Runnable>> desk) {
                    return take(part.applyAsLong(executionBudget::step));
                }

                @Override
                public boolean take(Long counted) {
                    total.addAndGet(counted);
                    return true;
                }
            })) {
        parallelExecutor.finish(parts);
    }
    return total.get();
}
```

- **Dòng 245.** [`GraphReadSession.countParts`](../graphdata/hop-dong.md#graphreadsessionjava): Đếm đỉnh hoặc cạnh của một loại mà không đọc nội dung, trừ khi có thứ đã hết hạn cần bỏ ra. [`LimitedGraphSession.helped`](#limitedgraphsessionhelped): Có thể có luồng khác giúp không.
- **Dòng 246.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 247.** Đặt trong `try` để tổ luôn được giải tán trước khi ảnh chụp dữ liệu đóng lại. `try (…)`: thứ mở trong ngoặc sẽ tự đóng khi ra khỏi khối, kể cả khi có lỗi.
- **Dòng 248.** `one` là đồ nghề của một luồng. Hàm trả về một người thợ biết đếm một khúc.
- **Dòng 261.** [`ParallelExecutor.finish`](#parallelexecutorfinish): Thêm những phần việc cuối cùng, rồi làm cho xong tất cả.

### `LimitedGraphSession.condition`

Đổi một phép so sánh trong câu thành điều kiện mà miền element tìm được, có thể bằng chỉ mục. Điều kiện này có thể nới hơn phép so sánh gốc nên bên gọi phải kiểm lại; rỗng nghĩa là không đổi được.

Đổi phép so trong câu Cypher thành điều kiện mà chỉ mục hiểu. Được phép **nới rộng**, không được phép làm sót.

*Ai gọi: [`MatchPlan.Hint.condition`](../query/ke-hoach.md#matchplanhintcondition), [`SearchStep.condition`](../query/gremlin.md#searchstepcondition).*

```java 270
public static Optional<Condition> condition(PropertyKey key, Operator operator, Object value) {
    boolean single = key.cardinality() == PropertyKey.Cardinality.SINGLE;
    boolean range = operator != Operator.EQ && operator != Operator.IN && operator != Operator.CONTAINS;
    if (single == (operator == Operator.CONTAINS)
            || range && !key.dataType().ordered()) {
        return Optional.empty();
    }
    if (operator == Operator.IN) {
        List<Object> usable = ((Collection<?>) value)
                .stream()
                        .map(item -> comparable(key, item))
                        .flatMap(Optional::stream)
                        .toList();
        return Optional.of(new Condition(key.name(), operator, usable));
    }
    // Số thực kiểu FLOAT bị làm tròn, nên phải lấy cả giá trị nằm đúng ở mép.
    Operator wide = key.dataType() != DataType.FLOAT
            ? operator
            : switch (operator) {
                case GT -> Operator.GTE;
                case LT -> Operator.LTE;
                default -> operator;
            };
    return comparable(key, value).map(usable -> new Condition(key.name(), wide, usable));
}
```

- **Dòng 274.** `range && !key.dataType().ordered()`: Kiểu không có thứ tự (ví dụ UUID) thì hỏi "lớn hơn" bằng chỉ mục là vô nghĩa.
- **Dòng 275.** `empty` của `Optional`: "không có gì", thay cho null.
- **Dòng 280.** [`LimitedGraphSession.comparable`](#limitedgraphsessioncomparable): Giá trị này nếu một thuộc tính kiểu đó có thể bằng nó, còn không thì rỗng.
- **Dòng 289.** `case GT -> Operator.GTE;`: `FLOAT` chỉ có khoảng 7 chữ số. Số 0.1 cất xuống đã lệch một chút, nên lấy luôn cả mép rồi để câu truy vấn kiểm lại chính xác.

### `LimitedGraphSession.comparable`

Giá trị này nếu một thuộc tính kiểu đó có thể bằng nó, còn không thì rỗng.

*Ai gọi: [`LimitedGraphSession.condition`](#limitedgraphsessioncondition).*

```java 297
private static Optional<Object> comparable(PropertyKey key, Object value) {
    return switch (key.dataType()) {
        case TEXT -> Optional.ofNullable(value instanceof String ? value : null);
        case BOOLEAN -> Optional.ofNullable(value instanceof Boolean ? value : null);
        case BYTE -> whole(value, Byte.MIN_VALUE, Byte.MAX_VALUE);
        case INT -> whole(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
        case LONG -> whole(value, Long.MIN_VALUE, Long.MAX_VALUE);
        case FLOAT -> real(value, Float.MAX_VALUE);
        case DOUBLE -> real(value, Double.MAX_VALUE);
        case DATE, UUID ->
            value == null ? Optional.empty() : Optional.of(Values.parse(key.name(), key.dataType(), value));
        case BLOB -> Optional.empty();
    };
}
```

- **Dòng 299.** `ofNullable` của `Optional`: gói một giá trị có thể là null.
- **Dòng 307.** [`Values.parse`](../schema/kieu.md#valuesparse-2): Giá trị đúng kiểu `type`.

### `LimitedGraphSession.whole (2)`

*Ai gọi: [`LimitedGraphSession.comparable`](#limitedgraphsessioncomparable).*

```java 312
private static Optional<Object> whole(Object value, long least, long most) {
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
        return Optional.empty();
    }
    BigDecimal exact = new BigDecimal(number.toString());
    boolean fits =
            exact.compareTo(BigDecimal.valueOf(least)) >= 0 && exact.compareTo(BigDecimal.valueOf(most)) <= 0;
    return fits && exact.stripTrailingZeros().scale() <= 0 ? Optional.of(exact.longValue()) : Optional.empty();
}
```

- **Dòng 319.** `exact.stripTrailingZeros().scale() <= 0`: Kiểm "có phải số nguyên không". 5.0 thì được, 5.5 thì không thuộc tính kiểu số nguyên nào bằng nó.

### `LimitedGraphSession.real`

*Ai gọi: [`LimitedGraphSession.comparable`](#limitedgraphsessioncomparable).*

```java 322
private static Optional<Object> real(Object value, double most) {
    return value instanceof Number number && Math.abs(number.doubleValue()) <= most
            ? Optional.of(number)
            : Optional.empty();
}
```

- **Dòng 323.** `Math.abs(number.doubleValue()) <= most`: Số quá lớn so với kiểu của thuộc tính thì không đổi được, trả về rỗng.

### `LimitedGraphSession.uuid`

*Ai gọi: [`LimitedGraphSession.meanings`](#limitedgraphsessionmeanings).*

```java 328
private static Optional<UUID> uuid(String text) {
    return text.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
            ? Optional.of(UUID.fromString(text))
            : Optional.empty();
}
```

- **Dòng 329.** `[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}`: Hình dạng của một UUID: 8-4-4-4-12 chữ số hệ 16. `matches` của `String`: cả chuỗi có đúng mẫu không.

### `LimitedGraphSession.number`

*Ai gọi: [`LimitedGraphSession.meanings`](#limitedgraphsessionmeanings).*

```java 334
private static Optional<Long> number(String text) {
    return text.matches("-?\\d{1,18}") ? Optional.of(Long.valueOf(text)) : Optional.empty();
}
```

### `LimitedGraphSession.LimitedGraphSession`

```java 47
public LimitedGraphSession(
        GraphReadSession view, ExecutionBudget executionBudget, int results, HelperThreads helperThreads) {
    this.view = view;
    this.executionBudget = executionBudget;
    this.results = results;
    this.helperThreads = helperThreads;
}
```

## `ParallelExecutor.java`

*Lớp, 458 dòng, `execution/session/ParallelExecutor.java`.*

Chạy một câu trên nhiều luồng mà kết quả y như trên một luồng (mẫu *Morsel-Driven Parallelism*). Câu được chia thành nhiều phần việc nhỏ xếp theo thứ tự. Luồng nào rảnh thì nhận phần kế tiếp, còn kết quả luôn được giao lại cho luồng chính đúng thứ tự đó. Phần nào nặng hơn hẳn thì luồng đang làm nó nhả bớt cho luồng rảnh (*Work Sharing*), nên một đỉnh có rất nhiều cạnh không bắt mọi luồng khác ngồi chờ.

Hai điều giữ cho cách này không cho kết quả khác. Phần nào tới lượt mà chưa ai nhận thì luồng chính tự làm theo lối thường. Và phần nào làm hỏng, vì bất cứ lý do gì, thì luồng chính cũng tự làm lại, nên lỗi của câu hiện ra đúng như khi chạy một luồng.

Lớp khó nhất module. Đọc phần "Tổ luồng" ở trang tổng quan trước.

Từ vựng dùng trong lớp:

| Từ | Nghĩa |
|---|---|
| `Piece` | Một miếng việc, nối với miếng sau thành hàng |
| `Lead` | Luồng chính: đưa việc, nhận kết quả theo thứ tự |
| `Worker` | Luồng giúp việc |
| `Desk` | Bàn làm việc: nơi để lại phần chưa làm |
| `claimed` | Miếng đã có người nhận |
| `shared` | Miếng đã nhả bớt việc ra phía sau |

- `<T>`: một phần việc
- `<R>`: kết quả của một phần việc

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự).
- Nhiều luồng cùng chạy: `TimeUnit` (đơn vị thời gian), `Condition` (chờ tới khi có người báo), `ReentrantLock` (khóa mà luồng đang giữ vào lại được).
- Hàm truyền như giá trị: `Function` (một vào, một ra).

### Khai báo

```java 23
public final class ParallelExecutor<T, R> implements AutoCloseable {
    /** Luồng chính chờ kết quả thì cứ chừng này lại xem câu có bị dừng không. */
    private static final long GLANCE = TimeUnit.MILLISECONDS.toNanos(50);
    /** Làm chưa được chừng này thì chưa nhả bớt việc, vì giao nhận cũng tốn công. */
    private static final long WORTHWHILE = TimeUnit.MICROSECONDS.toNanos(200);
    /** Được làm trước chừng này phần cho mỗi luồng, để kết quả chờ giao không chiếm hết bộ nhớ. */
    private static final int AHEAD = 4;
```

- **Dòng 23.** `implements`: `AutoCloseable`.
- **Dòng 25.** `private static final long GLANCE`: Luồng chính đang chờ thì 50 mili giây ngẩng lên một lần, xem câu có bị dừng không.
- **Dòng 27.** `private static final long WORTHWHILE`: 200 phần triệu giây. Mới làm được chút xíu mà đã chia thì tốn công hơn là làm luôn.
- **Dòng 29.** `private static final int AHEAD = 4;`: Bên nhận chậm hơn bên làm thì kết quả chất đống. Giới hạn 4 miếng cho mỗi luồng giữ bộ nhớ không phình. Tên khái niệm: *backpressure*.
- **Dòng 116.** `data`: [`LimitedGraphSession`](#limitedgraphsessionjava). Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`.
- **Dòng 117.** `helperThreads`: [`HelperThreads`](#helperthreadsjava). Những luồng rảnh có thể giúp một câu chạy nhanh hơn.
- **Dòng 118.** `hiring`: một vào, một ra.

### `ParallelExecutor.Lead`

Người đưa việc và nhận kết quả. Chỉ chạy trên luồng chính.

```java 32
public interface Lead<T, R> {
    /** Tự làm phần việc này theo lối thường. Trả về false là không cần làm gì thêm nữa. */
    boolean work(T task, Desk<T> desk);

    /** Nhận kết quả mà luồng khác làm. Trả về false là không cần làm gì thêm nữa. */
    boolean take(R result);
}
```

- **Dòng 34.** `work`. Người làm: [`ParallelSegment.work`](../query/chay.md#parallelsegmentwork). Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle).
- **Dòng 37.** `take`. Người làm: [`ParallelSegment.take`](../query/chay.md#parallelsegmenttake). Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle).

### `ParallelExecutor.Worker`

Một luồng giúp việc.

```java 41
@FunctionalInterface
public interface Worker<T, R> {
    /** Không bao giờ trả về null. */
    R work(T task, Desk<T> desk);
}
```

- **Dòng 41.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 44.** `work`. Người làm: [`ParallelSegment.Helper.work`](../query/chay.md#parallelsegmenthelperwork). Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).

### `ParallelExecutor.Desk`

Nơi luồng đang làm một phần việc để lại những gì nó chưa làm.

```java 48
public interface Desk<T> {
    /**
     * Có luồng đang ngồi không, và phần này làm cũng đã khá lâu. Khi đó nên dừng lại và {@link #leave} những gì
     * chưa làm.
     */
    boolean hungry();

    /**
     * Để lại những phần chưa làm; chúng được nối ngay sau phần đang làm. Sau đó chỉ còn việc trả kết quả của những
     * gì đã làm.
     */
    void leave(List<T> rest);

    /** Nên chia những gì để lại thành chừng này phần. */
    int parts();
}
```

- **Dòng 53.** `hungry`. Người làm: [`ParallelExecutor.Bench.hungry`](#parallelexecutorbenchhungry). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun).
- **Dòng 59.** `leave`. Người làm: [`ParallelExecutor.Bench.leave`](#parallelexecutorbenchleave). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun).
- **Dòng 62.** `parts`. Người làm: [`ParallelExecutor.Bench.parts`](#parallelexecutorbenchparts). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun).

### `ParallelExecutor.Dismissed`

Báo cho luồng giúp việc là không cần nó nữa.

```java 66
private static final class Dismissed extends RuntimeException {
```

- **Dòng 66.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `ParallelExecutor.Dismissed (tạo)`

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 67
Dismissed() {
    super(null, null, false, false);
}
```

### `ParallelExecutor.Piece`

Một phần việc, nối với phần đứng ngay sau nó.

Một phần việc trong danh sách.

```java 73
private static final class Piece<T, R> {
    private final T task;
    private Piece<T, R> next;
    private boolean claimed;
    private boolean done;
    /** Đã nhả bớt việc cho các phần đứng sau, nên {@code task} không còn đúng là việc của riêng nó. */
    private boolean shared;

    private R result;
    private long reads;

    Piece(T task) {
        this.task = task;
    }
}
```

- **Dòng 75.** `private Piece<T, R> next;`: Phần đứng ngay sau. Các phần nối thành chuỗi, nên chèn thêm phần mới vào giữa rất rẻ.
- **Dòng 76.** `private boolean claimed;`: Đã có luồng nhận làm.
- **Dòng 82.** `private long reads;`: Phần này đã đọc bao nhiêu, để cộng vào giới hạn của cả câu.

### `ParallelExecutor.Bench`

```java 89
private final class Bench implements Desk<T> {
    private Piece<T, R> piece;
    private long began;
    private List<T> left = List.of();
```

- **Dòng 89.** `implements`: [`Desk<T>`](#parallelexecutorjava) (Nơi luồng đang làm một phần việc để lại những gì nó chưa làm).
- **Dòng 92.** `left`: danh sách có thứ tự.

### `ParallelExecutor.Bench.begin`

*Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle), [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 94
void begin(Piece<T, R> next) {
    piece = next;
    began = System.nanoTime();
    left = List.of();
}
```

### `ParallelExecutor.Bench.hungry`

*Làm theo lời hứa của [`ParallelExecutor.Desk.hungry`](#parallelexecutordesk). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 100
@Override
public boolean hungry() {
    return (hungry || awaited == piece) && System.nanoTime() - began >= worthwhile;
}
```

- **Dòng 100.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.
- **Dòng 102.** Chia khi có người rảnh, hoặc khi luồng chính đang ngồi chờ đúng miếng này; và đã làm đủ lâu.

### `ParallelExecutor.Bench.leave`

*Làm theo lời hứa của [`ParallelExecutor.Desk.leave`](#parallelexecutordesk). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 105
@Override
public void leave(List<T> rest) {
    left = rest;
}
```

### `ParallelExecutor.Bench.parts`

*Làm theo lời hứa của [`ParallelExecutor.Desk.parts`](#parallelexecutordesk). Ai gọi: [`BranchRunner.run`](../query/chay.md#branchrunnerrun). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 110
@Override
public int parts() {
    return AHEAD * helperThreads.most();
}
```

- **Dòng 112.** [`HelperThreads.most`](#helperthreadsjava): Một câu mượn được nhiều nhất bao nhiêu luồng.

### `ParallelExecutor (tạo)`

- `hiring`: dựng cho mỗi luồng giúp việc một bộ đồ nghề riêng, vì đồ nghề không dùng chung được

*Ai gọi: [`LimitedGraphSession.crew`](#limitedgraphsessioncrew).*

```java 148
ParallelExecutor(
        LimitedGraphSession data,
        HelperThreads helperThreads,
        Function<LimitedGraphSession, Worker<T, R>> hiring,
        Lead<T, R> lead) {
    this.data = data;
    this.helperThreads = helperThreads;
    this.hiring = hiring;
    this.lead = lead;
    this.worthwhile = helperThreads.patience().isZero() ? 0 : WORTHWHILE;
    if (helperThreads.patience().isZero()) {
        open();
    } else {
        data.budget().later(helperThreads.patience(), this::open);
    }
}
```

- **Dòng 157.** [`HelperThreads.patience`](#helperthreadspatience): Câu chạy lâu hơn thế này mới đáng gọi thêm luồng.
- **Dòng 158.** `if (helperThreads.patience().isZero()) {`: Bài kiểm thử đặt thời gian chờ bằng 0 để mọi câu đều chạy nhiều luồng ngay.
- **Dòng 161.** `data.budget().later(helperThreads.patience(), this::open);`: Bình thường: câu chạy quá 2 ms thì đồng hồ gọi `open`.

### `ParallelExecutor.give`

Thêm một phần việc. Trả về false khi không cần làm gì thêm nữa.

*Ai gọi: [`ParallelSegment.share`](../query/chay.md#parallelsegmentshare). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 168
public boolean give(T task) {
    put(false, List.of(task));
    while (size > (open ? AHEAD * helperThreads.most() : 0)) {
        if (!settle()) {
            return false;
        }
    }
    while (firstDone()) {
        if (!settle()) {
            return false;
        }
    }
    return true;
}
```

- **Dòng 169.** [`ParallelExecutor.put`](#parallelexecutorput): Nối các phần việc vào đầu hoặc cuối hàng.
- **Dòng 170.** `while (size > (open ? AHEAD * helperThreads.most() : 0)) {`: Chưa mở tổ thì giới hạn là 0: đưa miếng nào làm luôn miếng đó, đúng như chạy một luồng.
- **Dòng 171.** [`ParallelExecutor.settle`](#parallelexecutorsettle): Xong phần đầu hàng: chưa ai nhận thì tự làm, có người nhận rồi thì chờ.
- **Dòng 175.** `while (firstDone())`: Kết quả nào đã xong ở đầu hàng thì giao luôn.

### `ParallelExecutor.finish`

Thêm những phần việc cuối cùng, rồi làm cho xong tất cả.

Đưa nốt những miếng cuối, rồi làm hoặc chờ cho hết hàng.

*Ai gọi: [`LimitedGraphSession.count`](#limitedgraphsessioncount), [`ParallelSegment.end`](../query/chay.md#parallelsegmentend). Kiểm thử gọi thẳng: `ParallelExecutorTest`.*

```java 184
public boolean finish(Collection<T> tasks) {
    put(false, tasks);
    while (size > 0) {
        if (!settle()) {
            return false;
        }
    }
    return true;
}
```

### `ParallelExecutor.open`

*Ai gọi: [`ParallelExecutor`](#parallelexecutor-tạo).*

```java 194
private void open() {
    lock.lock();
    try {
        open = true;
        changed();
    } finally {
        lock.unlock();
    }
    recruit();
}
```

- **Dòng 195.** `lock` của `ReentrantLock`: giữ khóa, có người đang giữ thì chờ.
- **Dòng 198.** [`ParallelExecutor.changed`](#parallelexecutorchanged): Gọi khi đang giữ khóa, mỗi khi có gì đổi.
- **Dòng 199.** `} finally {`: Mẫu chuẩn với khóa: `lock()` rồi `try`, và `unlock()` trong `finally`. Lỗi giữa chừng mà không mở khóa thì mọi luồng khác đứng mãi. `finally`: luôn chạy, dù bên trên thành công hay lỗi.
- **Dòng 200.** `unlock` của `ReentrantLock`: nhả khóa. Luôn đặt trong `finally` để lỗi cũng nhả.
- **Dòng 202.** [`ParallelExecutor.recruit`](#parallelexecutorrecruit): Còn việc chưa ai nhận mà không ai đang rảnh thì mượn thêm luồng.

### `ParallelExecutor.settle`

Xong phần đầu hàng: chưa ai nhận thì tự làm, có người nhận rồi thì chờ.

*Ai gọi: [`ParallelExecutor.give`](#parallelexecutorgive), [`ParallelExecutor.finish`](#parallelexecutorfinish).*

```java 206
private boolean settle() {
    Piece<T, R> piece = takeFirst();
    ExecutionBudget executionBudget = data.budget();
    boolean fits = piece.reads <= executionBudget.left();
    if (piece.result != null && (fits || piece.shared)) {
        executionBudget.add(piece.reads);
        if (!fits) {
            executionBudget.read();
        }
        return lead.take(piece.result);
    }
    bench.begin(piece);
    boolean more = lead.work(piece.task, bench);
    if (more) {
        put(true, bench.left);
    }
    return more;
}
```

- **Dòng 207.** [`ParallelExecutor.takeFirst`](#parallelexecutortakefirst): Lấy phần đầu hàng ra.
- **Dòng 208.** `ExecutionBudget executionBudget = data.budget();`: Luồng kia đọc thay ta bao nhiêu thì ta trả tiền bấy nhiêu. Không đủ tiền thì bỏ kết quả đó và tự làm lại, để lỗi "đọc quá nhiều" xảy ra đúng chỗ như khi chạy một luồng. `ExecutionBudget executionBudget = data.budget();`: Miếng đã chia ra thì không làm lại được nữa, nên báo hết tiền luôn.
- **Dòng 209.** [`ExecutionBudget.left`](#executionbudgetleft): Còn được đọc bao nhiêu lần.
- **Dòng 211.** [`ExecutionBudget.add`](#executionbudgetadd): Tính những lần đọc mà luồng khác đã làm thay.
- **Dòng 213.** [`ExecutionBudget.read`](#executionbudgetread): Tính một lần đọc hoặc ghi một đỉnh, một cạnh.
- **Dòng 215.** [`ParallelExecutor.Lead.take`](#parallelexecutorlead): Nhận kết quả mà luồng khác làm.
- **Dòng 218.** [`ParallelExecutor.Lead.work`](#parallelexecutorlead): Tự làm phần việc này theo lối thường.
- **Dòng 219.** `if (more) {`: Luồng chính cũng có thể nhả bớt việc. Phần để lại đặt lên **đầu** hàng, vì đó là phần kế tiếp theo thứ tự.

### `ParallelExecutor.takeFirst`

Lấy phần đầu hàng ra. Phần đó chưa có kết quả nghĩa là luồng chính phải tự làm.

*Ai gọi: [`ParallelExecutor.settle`](#parallelexecutorsettle).*

```java 226
private Piece<T, R> takeFirst() {
    while (true) {
        lock.lock();
        try {
            Piece<T, R> piece = first;
            if (piece.claimed && !piece.done) {
                awaited = piece;
                ready.awaitNanos(GLANCE);
            }
            if (!piece.claimed || piece.done) {
                awaited = null;
                first = piece.next;
                if (first == null) {
                    last = null;
                }
                size--;
                changed();
                return piece;
            }
        } catch (InterruptedException e) {
            throw data.budget().timeout();
        } finally {
            lock.unlock();
        }
        data.budget().check();
    }
}
```

- **Dòng 233.** `ready.awaitNanos(GLANCE);`: Ngủ tối đa 50 ms, và **nhả khóa trong lúc ngủ** để người khác làm việc được.
- **Dòng 245.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.
- **Dòng 246.** `throw data.budget().timeout();`: Bị ngắt trong lúc chờ nghĩa là hết giờ hoặc bị dừng.
- **Dòng 250.** [`ExecutionBudget.check`](#executionbudgetcheck): Xem câu còn được chạy tiếp không, không thì ném lỗi.

### `ParallelExecutor.firstDone`

*Ai gọi: [`ParallelExecutor.give`](#parallelexecutorgive).*

```java 254
private boolean firstDone() {
    lock.lock();
    try {
        return first != null && first.done;
    } finally {
        lock.unlock();
    }
}
```

### `ParallelExecutor.close`

Cho mọi luồng giúp việc nghỉ và chờ tới khi luồng cuối cùng rời đi, vì ngay sau đó dữ liệu có thể bị đóng.

*Ai gọi: [`QueryPipeline.dismiss`](../query/chay.md#querypipelinedismiss).*

```java 264
@Override
public void close() {
    data.budget().later(helperThreads.patience(), null);
    lock.lock();
    try {
        closed = true;
        work.signalAll();
        while (members > 0) {
            ready.awaitUninterruptibly();
        }
        data.budget().threads(used + 1);
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 271.** `while (members > 0) {`: Đợi luồng cuối cùng rời đi. Sau hàm này ảnh chụp dữ liệu bị đóng, còn ai đang đọc là cả tiến trình sập.

### `ParallelExecutor.put`

Nối các phần việc vào đầu hoặc cuối hàng.

Khi đã nối xong thì ra khỏi khóa rồi mới gọi thêm người.

*Ai gọi: [`ParallelExecutor.give`](#parallelexecutorgive), [`ParallelExecutor.finish`](#parallelexecutorfinish), [`ParallelExecutor.settle`](#parallelexecutorsettle).*

```java 283
private void put(boolean ahead, Collection<T> tasks) {
    if (tasks.isEmpty()) {
        return;
    }
    lock.lock();
    try {
        insert(ahead ? null : last, tasks);
    } finally {
        lock.unlock();
    }
    recruit();
}
```

- **Dòng 289.** [`ParallelExecutor.insert`](#parallelexecutorinsert): Nối các phần việc vào ngay sau `after`; null là đặt lên đầu.

### `ParallelExecutor.insert`

Nối các phần việc vào ngay sau `after`; null là đặt lên đầu.

Chèn vào danh sách liên kết. Dùng danh sách tự viết vì cần chèn vào **giữa** hàng, ngay sau một miếng đã biết.

*Ai gọi: [`ParallelExecutor.put`](#parallelexecutorput), [`ParallelExecutor.deliver`](#parallelexecutordeliver).*

```java 297
private void insert(Piece<T, R> after, Collection<T> tasks) {
    Piece<T, R> at = after;
    for (T task : tasks) {
        Piece<T, R> piece = new Piece<>(task);
        piece.next = at == null ? first : at.next;
        if (at == null) {
            first = piece;
        } else {
            at.next = piece;
        }
        if (piece.next == null) {
            last = piece;
        }
        at = piece;
        size++;
    }
    changed();
}
```

### `ParallelExecutor.next`

Phần kế tiếp mà luồng giúp việc được nhận: chưa ai nhận, và không đứng quá xa phần đang chờ giao. Luồng chính mà đang ngồi chờ thì phần nó sắp tới lượt làm được để dành cho nó, không thì nó cứ phải chờ mãi.

*Ai gọi: [`ParallelExecutor.changed`](#parallelexecutorchanged), [`ParallelExecutor.recruit`](#parallelexecutorrecruit), [`ParallelExecutor.claim`](#parallelexecutorclaim).*

```java 320
private Piece<T, R> next() {
    int seen = 0;
    boolean reserved = awaited != null;
    for (Piece<T, R> piece = first;
            piece != null && seen < AHEAD * helperThreads.most();
            piece = piece.next, seen++) {
        if (!piece.claimed && !reserved) {
            return piece;
        }
        reserved &= piece.done;
    }
    return null;
}
```

- **Dòng 322.** `boolean reserved = awaited != null;`: Luồng chính đang chờ miếng 5. Miếng 6 chưa ai nhận thì để dành cho nó, vì xong miếng 5 là nó cần ngay.
- **Dòng 329.** `reserved &= piece.done;`: Vẫn "để dành" cho tới khi gặp miếng đầu tiên chưa xong. `&=` là "và rồi gán lại".

### `ParallelExecutor.changed`

Gọi khi đang giữ khóa, mỗi khi có gì đổi.

*Ai gọi: [`ParallelExecutor.open`](#parallelexecutoropen), [`ParallelExecutor.takeFirst`](#parallelexecutortakefirst), [`ParallelExecutor.insert`](#parallelexecutorinsert), [`ParallelExecutor.claim`](#parallelexecutorclaim), [`ParallelExecutor.deliver`](#parallelexecutordeliver), [`ParallelExecutor.leave`](#parallelexecutorleave).*

```java 335
private void changed() {
    boolean waiting = open && next() != null;
    hungry = open && !waiting && (idle > 0 || members < helperThreads.most() && !refused);
    if (waiting && idle > 0) {
        work.signal();
    }
}
```

- **Dòng 336.** [`ParallelExecutor.next`](#parallelexecutornext): Phần kế tiếp mà luồng giúp việc được nhận: chưa ai nhận, và không đứng quá xa phần đang chờ giao.
- **Dòng 337.** Đói việc là: hàng không còn miếng nào để nhận, mà có người rảnh hoặc còn gọi thêm người được.
- **Dòng 338.** `if (waiting && idle > 0) {`: Đánh thức một người, không đánh thức tất cả.

### `ParallelExecutor.recruit`

Còn việc chưa ai nhận mà không ai đang rảnh thì mượn thêm luồng.

*Ai gọi: [`ParallelExecutor.open`](#parallelexecutoropen), [`ParallelExecutor.put`](#parallelexecutorput), [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 344
private void recruit() {
    while (true) {
        lock.lock();
        try {
            if (!open || closed || refused || idle > 0 || members == helperThreads.most() || next() == null) {
                return;
            }
            members++;
            idle++;
        } finally {
            lock.unlock();
        }
        if (!helperThreads.run(this::help)) {
            lock.lock();
            try {
                refused = true;
            } finally {
                lock.unlock();
            }
            leave(false);
            return;
        }
    }
}
```

- **Dòng 356.** `if (!helperThreads.run(this::help)) {`: Mượn luồng ở ngoài khóa, vì việc này có thể lâu.
- **Dòng 359.** `refused = true;`: Hết luồng cho mượn thì thôi, không hỏi đi hỏi lại.

### `ParallelExecutor.help`

Cuộc đời của một luồng giúp việc: nhận miếng, làm, trả, lặp lại tới khi hết.

*Ai gọi: [`ParallelExecutor.recruit`](#parallelexecutorrecruit).*

```java 371
private void help() {
    boolean helped = false;
    try {
        ExecutionBudget executionBudget = data.budget().helper(() -> {
            if (closed) {
                throw new Dismissed();
            }
        });
        Bench desk = new Bench();
        Worker<T, R> worker = null;
        for (Piece<T, R> piece = claim(); piece != null; piece = claim()) {
            recruit();
            long before = executionBudget.reads();
            R result = null;
            try {
                executionBudget.allow(data.budget().left());
                if (worker == null) {
                    worker = hiring.apply(data.with(executionBudget));
                }
                desk.begin(piece);
                result = worker.work(piece.task, desk);
                helped = true;
            } catch (RuntimeException | StackOverflowError e) {
                // Luồng chính sẽ tự làm lại phần này. Đồ nghề đang dở dang nên bỏ.
                worker = null;
            } finally {
                deliver(piece, result, executionBudget.reads() - before, result == null ? List.of() : desk.left);
            }
        }
    } finally {
        leave(helped);
    }
}
```

- **Dòng 374.** [`ExecutionBudget.helper`](#executionbudgethelper): Phần của một luồng giúp việc: cùng hạn giờ, nhưng đếm số lần đọc riêng.
- **Dòng 381.** [`ParallelExecutor.claim`](#parallelexecutorclaim): Phần kế tiếp, chờ nếu chưa có.
- **Dòng 386.** `executionBudget.allow(data.budget().left());`: Được tiêu tối đa bằng số câu còn lại lúc này. `executionBudget.allow(data.budget().left());`: Dựng đồ nghề ở miếng đầu tiên, dùng lại cho các miếng sau.
- **Dòng 388.** [`LimitedGraphSession.with`](#limitedgraphsessionwith): Cùng dữ liệu, nhưng tính vào phần khác.
- **Dòng 391.** [`ParallelExecutor.Worker.work`](#parallelexecutorworker): Không bao giờ trả về null.
- **Dòng 393.** `} catch (RuntimeException | StackOverflowError e) {`: Không báo lỗi từ đây. Để trống kết quả, luồng chính sẽ tự làm lại miếng đó và gặp đúng lỗi ấy nếu nó có thật.
- **Dòng 397.** Trong `finally`: hỏng cũng phải báo "xong", nếu không luồng chính chờ mãi.

### `ParallelExecutor.claim`

Phần kế tiếp, chờ nếu chưa có. Null là hết việc.

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 406
private Piece<T, R> claim() {
    lock.lock();
    try {
        while (!closed) {
            Piece<T, R> piece = next();
            if (piece != null) {
                piece.claimed = true;
                idle--;
                changed();
                return piece;
            }
            work.awaitUninterruptibly();
        }
        return null;
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 417.** `work.awaitUninterruptibly();`: Chưa có việc thì ngủ. Vòng `while` để kiểm lại sau khi thức, vì có thể bị gọi dậy mà việc đã bị người khác lấy.

### `ParallelExecutor.deliver`

*Ai gọi: [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 425
private void deliver(Piece<T, R> piece, R result, long reads, List<T> left) {
    lock.lock();
    try {
        piece.result = result;
        piece.reads = reads;
        piece.done = true;
        piece.shared = !left.isEmpty();
        idle++;
        if (piece.shared) {
            insert(piece, left);
        } else {
            changed();
        }
        ready.signal();
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 433.** `if (piece.shared) {`: Phần nhả ra được nối ngay sau miếng này, nên thứ tự kết quả vẫn đúng.

### `ParallelExecutor.leave`

*Ai gọi: [`ParallelExecutor.recruit`](#parallelexecutorrecruit), [`ParallelExecutor.help`](#parallelexecutorhelp).*

```java 444
private void leave(boolean helped) {
    lock.lock();
    try {
        members--;
        idle--;
        if (helped) {
            used++;
        }
        changed();
        ready.signal();
    } finally {
        lock.unlock();
    }
}
```

- **Dòng 445.** `lock.lock();`: Mọi biến đếm của đội chỉ được sửa khi giữ khóa.
- **Dòng 449.** `if (helped) {`: Đếm số luồng đã thật sự làm được gì, để báo ở phần "chạy hết bao lâu".
- **Dòng 453.** `ready.signal();`: Người đang chờ dậy xem lại: có thể đã xong hết.

### `ParallelExecutor.data`

```java 116
private final LimitedGraphSession data;
```

### `ParallelExecutor.helperThreads`

```java 117
private final HelperThreads helperThreads;
```

### `ParallelExecutor.hiring`

```java 118
private final Function<LimitedGraphSession, Worker<T, R>> hiring;
```

### `ParallelExecutor.lead`

```java 119
private final Lead<T, R> lead;
```

### `ParallelExecutor.worthwhile`

```java 120
private final long worthwhile;
```

### `ParallelExecutor.bench`

```java 121
private final Bench bench = new Bench();
```

### `ParallelExecutor.lock`

```java 122
private final ReentrantLock lock = new ReentrantLock();
```

- **Dòng 122.** `private final ReentrantLock lock = new ReentrantLock();`: Một khóa duy nhất bảo vệ cả hàng. Mọi thao tác trong khóa đều rất ngắn.

### `ParallelExecutor.ready`

```java 123
private final Condition ready = lock.newCondition();
```

- **Dòng 123.** `private final Condition ready = lock.newCondition();`: Phòng chờ của luồng chính: "có kết quả rồi thì gọi tôi".

### `ParallelExecutor.work`

```java 124
private final Condition work = lock.newCondition();
```

- **Dòng 124.** `private final Condition work = lock.newCondition();`: Phòng chờ của luồng giúp việc: "có việc thì gọi tôi".

### `ParallelExecutor.first`

```java 126
private Piece<T, R> first;
```

### `ParallelExecutor.last`

```java 128
private Piece<T, R> last;
```

### `ParallelExecutor.size`

```java 129
private int size;
```

### `ParallelExecutor.members`

```java 131
private int members;
```

### `ParallelExecutor.idle`

```java 133
private int idle;
```

### `ParallelExecutor.used`

```java 135
private int used;
```

### `ParallelExecutor.open`

```java 137
private boolean open;
```

### `ParallelExecutor.refused`

```java 139
private boolean refused;
```

### `ParallelExecutor.hungry`

```java 141
private volatile boolean hungry;
```

- **Dòng 141.** `private volatile boolean hungry;`: Có người đang rảnh mà không có việc. Luồng đang làm miếng to nhìn vào đây để biết nên chia bớt.

### `ParallelExecutor.awaited`

```java 143
private volatile Piece<T, R> awaited;
```

### `ParallelExecutor.closed`

```java 145
private volatile boolean closed;
```

## `WriteNeeded.java`

*Loại lỗi, 8 dòng, `execution/session/WriteNeeded.java`.*

Câu đang chạy ở chế độ chỉ đọc nhưng lại cần ghi. Khi đó nó được chạy lại từ đầu trong một giao dịch ghi.

Ngoại lệ dùng như một **tín hiệu**, không phải lỗi. Không có câu chữ và không ghi vết gọi hàm nên ném ra gần như không tốn gì.

### Khai báo

```java 4
public final class WriteNeeded extends RuntimeException {
```

- **Dòng 4.** `extends RuntimeException`: thừa hưởng mọi hàm của lớp đó.

### `WriteNeeded (tạo)`

*Ai gọi: [`LimitedGraphSession.editor`](#limitedgraphsessioneditor).*

```java 5
WriteNeeded() {
    super(null, null, false, false);
}
```

## `execution/traversal/package-info.java`

Cách đi trong đồ thị mà Cypher, các thuật toán và phần AI cùng dùng, nên phải nằm dưới cả ba.

```java 2
@NamedInterface("traversal")
package vn.graphplatform.execution.traversal;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `traversal`. Module khác khai `tên-module::traversal` thì mới được dùng.

## `ShortestPaths.java`

*Lớp, 246 dòng, `execution/traversal/ShortestPaths.java`.*

Tìm những đường ít cạnh nhất giữa hai đỉnh. Loang từng lớp từ cả hai đầu tới khi gặp nhau (Bidirectional BFS), lần nào cũng loang bên đang có ít đỉnh hơn, nên phải đọc ít hơn nhiều so với loang từ một đầu.

Tìm đường ngắn nhất từ An tới Bình. Loang từ **cả hai đầu**.

Vì sao nhanh hơn? Mỗi người quen 100 người. Loang 4 bước từ một đầu là 100⁴ = 100 triệu người. Loang 2 bước từ mỗi đầu là 2 × 100² = 20 nghìn người.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `ArrayDeque` (hàng đợi thêm bớt nhanh ở hai đầu), `ArrayList` (danh sách co giãn được), `Deque` (hàng đợi hai đầu), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `Iterator` (lấy từng phần tử một, không cần có sẵn tất cả), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Predicate` (một vào, đúng/sai ra).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Edge`](../graphdata/kieu.md#edgejava).

### Khai báo

```java 22
public final class ShortestPaths {
```

### `ShortestPaths.Steps`

Những cạnh đi tiếp được từ một đỉnh. `forward` là false khi đang lần ngược từ đích về.

```java 24
@FunctionalInterface
public interface Steps {
    Stream<Edge> from(Object vertex, boolean forward);
}
```

- **Dòng 24.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 26.** `from`. Ai gọi: [`ShortestPaths.Picky.edges`](#shortestpathspickyedges), [`ShortestPaths.Side.grow`](#shortestpathssidegrow).

### `ShortestPaths.Hop`

Qua cạnh này thì tới đỉnh kia.

```java 30
private record Hop(Edge edge, Object vertex) {}
```

### `ShortestPaths.find`

Đưa cho `found` từng đường, mỗi đường là các cạnh theo thứ tự đi từ `source`. Trả về false nếu bên nhận bảo dừng.

- `most`: số cạnh nhiều nhất của một đường
- `all`: lấy mọi đường ngắn nhất, hay chỉ một

*Ai gọi: [`GraphSearch.connect`](../ai/tra-loi.md#graphsearchconnect), [`UnweightedPaths.shortest`](../algorithm/tu-vai-dinh.md#unweightedpathsshortest-2), [`ShortestPaths.find`](#shortestpathsfind-2), [`ShortestPathFinder.find`](../query/tim-mau.md#shortestpathfinderfind).*

```java 41
public static boolean find(
        Steps steps, Object source, Object target, long most, boolean all, Predicate<List<Edge>> found) {
    if (source.equals(target)) {
        return found.test(List.of());
    }
    Side start = new Side(source, true);
    Side end = new Side(target, false);
    Set<Object> meeting = new LinkedHashSet<>();
    for (long length = 1; meeting.isEmpty(); length++) {
        if (length > most || start.front.isEmpty() || end.front.isEmpty()) {
            return true;
        }
        Side near = start.front.size() <= end.front.size() ? start : end;
        Side far = near == start ? end : start;
        near.grow(steps, all);
        near.front.stream()
                .filter(far.back::containsKey)
                .limit(all ? Long.MAX_VALUE : 1)
                .forEach(meeting::add);
    }
    // Từ chỗ gặp nhau, lần ngược về đầu để biết từ mỗi đỉnh phải đi cạnh nào thì tới đích.
    Map<Object, List<Hop>> next = new HashMap<>();
    Set<Object> layer = meeting;
    for (int i = 0; i < start.depth; i++) {
        Set<Object> before = new LinkedHashSet<>();
        for (Object vertex : layer) {
            for (Hop hop : start.back.get(vertex)) {
                next.computeIfAbsent(hop.vertex, any -> new ArrayList<>(1)).add(new Hop(hop.edge, vertex));
                before.add(hop.vertex);
            }
        }
        layer = before;
    }
    return walk(
            source, target, vertex -> next.containsKey(vertex) ? next.get(vertex) : end.back.get(vertex), found);
}
```

- **Dòng 43.** `if (source.equals(target)) {`: Từ An tới An là con đường không có cạnh nào.
- **Dòng 50.** Quá số bước cho phép, hoặc một đầu đã loang hết mà không gặp: không có đường.
- **Dòng 53.** Luôn loang bên đang nhỏ hơn. Một đầu là người nổi tiếng thì ta loang từ đầu kia.
- **Dòng 56.** `near.front.stream()`: Đỉnh vừa tới mà bên kia đã tới rồi là chỗ gặp nhau.
- **Dòng 59.** `forEach` của `Stream`: làm một việc với từng phần tử.
- **Dòng 68.** Lật lại hướng đi, để đi xuôi từ An tới Bình. `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn.
- **Dòng 74.** [`ShortestPaths.walk`](#shortestpathswalk): Nhánh nào cũng dẫn tới đích, vì chỉ còn lại những cạnh nằm trên một đường ngắn nhất.

### `ShortestPaths.find (2)`

Như trên, nhưng chỉ nhận những đường đạt `good`. Không đường ngắn nhất nào đạt thì xét tới những đường dài hơn một cạnh, rồi hai cạnh… Cách này phải thử từng đường nên tốn hơn nhiều; điều kiện nào xét được trên từng cạnh thì nên đưa vào `steps`.

Dùng khi câu có điều kiện trên **cả đường**, ví dụ "tổng tiền trên đường dưới 1 tỷ". Phải thử từng đường nên chậm hơn nhiều.

*Ai gọi: [`ShortestPathFinder.find`](../query/tim-mau.md#shortestpathfinderfind).*

```java 83
public static boolean find(
        Steps steps,
        Object source,
        Object target,
        long most,
        boolean all,
        Predicate<List<Edge>> good,
        Predicate<List<Edge>> found) {
    Picky picky = new Picky(steps, target, all, good, found);
    find(steps, source, target, most, true, picky::take);
    while (!picky.done && picky.longer && picky.length < most) {
        picky.tryLonger(source);
    }
    return !picky.stopped;
}
```

- **Dòng 92.** [`ShortestPaths.find`](#shortestpathsfind): Đưa cho `found` từng đường, mỗi đường là các cạnh theo thứ tự đi từ `source`. [`ShortestPaths.Picky.take`](#shortestpathspickytake): Trả về false nếu không cần xét thêm đường nào nữa.
- **Dòng 94.** [`ShortestPaths.Picky.tryLonger`](#shortestpathspickytrylonger): Đi thử mọi đường dài hơn một cạnh, không đi lại cạnh nào.

### `ShortestPaths.Picky`

Thử lần lượt từng đường, ngắn trước dài sau.

```java 100
private static final class Picky {
    private final Steps steps;
    private final Object target;
    private final boolean all;
    private final Predicate<List<Edge>> good;
    private final Predicate<List<Edge>> found;
    /** Đang xét những đường có bấy nhiêu cạnh. */
    private int length;
    /** Còn có thể có đường dài hơn. */
    private boolean longer;

    private boolean done;
    private boolean stopped;

    Picky(Steps steps, Object target, boolean all, Predicate<List<Edge>> good, Predicate<List<Edge>> found) {
        this.steps = steps;
        this.target = target;
        this.all = all;
        this.good = good;
        this.found = found;
    }
```

- **Dòng 104.** `good`: một vào, đúng/sai ra.

### `ShortestPaths.Picky.take`

Trả về false nếu không cần xét thêm đường nào nữa.

*Ai gọi: [`ShortestPaths.find`](#shortestpathsfind-2), [`ShortestPaths.Picky.tryLonger`](#shortestpathspickytrylonger).*

```java 123
private boolean take(List<Edge> path) {
    length = path.size();
    longer = true;
    if (!good.test(path)) {
        return true;
    }
    done = true;
    stopped = !found.test(path);
    return all && !stopped;
}
```

- **Dòng 126.** `if (!good.test(path)) {`: Đường này không đúng điều kiện, tìm tiếp.
- **Dòng 130.** `stopped = !found.test(path);`: `found` trả `false` nghĩa là người nhận đã đủ.
- **Dòng 131.** `return all && !stopped;`: Chỉ đi tiếp khi muốn lấy **mọi** đường ngắn nhất và chưa ai bảo dừng.

### `ShortestPaths.Picky.tryLonger`

Đi thử mọi đường dài hơn một cạnh, không đi lại cạnh nào.

Đi thử theo chiều sâu, lùi lại khi hết lối. Dùng ngăn xếp tự giữ thay cho đệ quy, để đường dài không làm tràn bộ nhớ gọi hàm.

*Ai gọi: [`ShortestPaths.find`](#shortestpathsfind-2).*

```java 135
private void tryLonger(Object source) {
    length++;
    longer = false;
    List<Edge> path = new ArrayList<>();
    Set<Object> walked = new HashSet<>();
    Deque<Object> stops = new ArrayDeque<>(List.of(source));
    Deque<Iterator<Edge>> choices = new ArrayDeque<>(List.of(edges(source)));
    while (!choices.isEmpty()) {
        if (!choices.peek().hasNext()) {
            choices.pop();
            stops.pop();
            if (!path.isEmpty()) {
                walked.remove(path.removeLast().id());
            }
            continue;
        }
        Edge edge = choices.peek().next();
        if (walked.contains(edge.id())) {
            continue;
        }
        Object other = edge.other(stops.peek());
        path.add(edge);
        if (path.size() < length) {
            walked.add(edge.id());
            stops.push(other);
            choices.push(edges(other));
            continue;
        }
        longer = true;
        if (other.equals(target) && !take(List.copyOf(path))) {
            return;
        }
        path.removeLast();
    }
}
```

- **Dòng 143.** `peek` của `Deque`: nhìn đầu hàng mà không lấy ra.
- **Dòng 144.** `choices.pop();`: Hết lối ở đỉnh này thì lùi một bước. `pop` của `Deque`: lấy ra từ đầu.
- **Dòng 147.** `removeLast` của `List`: bỏ và trả về phần tử cuối.
- **Dòng 149.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 152.** `if (walked.contains(edge.id())) {`: Không đi lại một cạnh hai lần trong cùng một đường, nếu không sẽ quay vòng.
- **Dòng 155.** [`Edge.other`](../graphdata/kieu.md#edgeother): Đỉnh ở đầu bên kia.
- **Dòng 159.** `push` của `Deque`: đặt lên đầu.
- **Dòng 164.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `ShortestPaths.Picky.edges`

*Ai gọi: [`ShortestPaths.Picky.tryLonger`](#shortestpathspickytrylonger).*

```java 171
private Iterator<Edge> edges(Object vertex) {
    try (Stream<Edge> edges = steps.from(vertex, true)) {
        return edges.toList().iterator();
    }
}
```

### `ShortestPaths.Next`

```java 178
@FunctionalInterface
private interface Next {
    List<Hop> from(Object vertex);
}
```

- **Dòng 178.** [`@FunctionalInterface`](../annotation.md#functionalinterface) Interface có một hàm duy nhất, nên truyền lambda vào được.
- **Dòng 180.** `from`. Ai gọi: [`ShortestPaths.walk`](#shortestpathswalk).

### `ShortestPaths.walk`

Nhánh nào cũng dẫn tới đích, vì chỉ còn lại những cạnh nằm trên một đường ngắn nhất.

Đi ra từng đường ngắn nhất, đường này xong mới tới đường khác. Không gom hết vào bộ nhớ, vì số đường có thể rất lớn.
Đi theo chiều sâu nhưng không dùng hàm tự gọi mình, vì đường dài hàng nghìn bước sẽ tràn ngăn xếp.

*Ai gọi: [`ShortestPaths.find`](#shortestpathsfind).*

```java 184
private static boolean walk(Object source, Object target, Next next, Predicate<List<Edge>> found) {
    List<Edge> path = new ArrayList<>();
    Deque<Iterator<Hop>> choices = new ArrayDeque<>();
    choices.push(next.from(source).iterator());
    while (!choices.isEmpty()) {
        if (!choices.peek().hasNext()) {
            choices.pop();
            if (!path.isEmpty()) {
                path.removeLast();
            }
            continue;
        }
        Hop hop = choices.peek().next();
        path.add(hop.edge);
        if (!hop.vertex.equals(target)) {
            choices.push(next.from(hop.vertex).iterator());
            continue;
        }
        if (!found.test(List.copyOf(path))) {
            return false;
        }
        path.removeLast();
    }
    return true;
}
```

- **Dòng 186.** `Deque<Iterator<Hop>> choices = new ArrayDeque<>();`: Ngăn xếp tự quản. Mỗi tầng là những ngả còn chưa đi ở một đỉnh.
- **Dòng 189.** `if (!choices.peek().hasNext()) {`: Hết ngả ở đỉnh này thì lùi một bước.
- **Dòng 197.** `path.add(hop.edge);`: Bước tới.
- **Dòng 202.** `if (!found.test(List.copyOf(path))) {`: Đưa ra một **bản chép**, vì `path` còn bị sửa ở các bước sau.

### `ShortestPaths.Side`

Phần đã loang được từ một đầu.

```java 211
private static final class Side {
    private final boolean forward;
    /** Từ mỗi đỉnh đã tới, đi cạnh nào thì về gần đầu này hơn một bước. */
    private final Map<Object, List<Hop>> back = new HashMap<>();

    private Set<Object> front;
    private int depth;
```

- **Dòng 216.** `front`: tập hợp không trùng.

### `ShortestPaths.Side (tạo)`

*Ai gọi: [`ShortestPaths.find`](#shortestpathsfind).*

```java 219
Side(Object vertex, boolean forward) {
    this.forward = forward;
    back.put(vertex, List.of());
    front = Set.of(vertex);
}
```

- **Dòng 222.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `ShortestPaths.Side.grow`

*Ai gọi: [`ShortestPaths.find`](#shortestpathsfind).*

```java 225
void grow(Steps steps, boolean all) {
    Map<Object, List<Hop>> layer = new LinkedHashMap<>();
    for (Object vertex : front) {
        try (Stream<Edge> edges = steps.from(vertex, forward)) {
            edges.forEach(edge -> {
                Object other = edge.source().equals(vertex) ? edge.target() : edge.source();
                if (back.containsKey(other)) {
                    return;
                }
                List<Hop> hops = layer.computeIfAbsent(other, any -> new ArrayList<>(1));
                if (all || hops.isEmpty()) {
                    hops.add(new Hop(edge, vertex));
                }
            });
        }
    }
    back.putAll(layer);
    front = layer.keySet();
    depth++;
}
```

- **Dòng 231.** `if (back.containsKey(other)) {`: Đã tới bằng đường ngắn hơn hoặc bằng thì bỏ. `return` ở đây chỉ thoát khỏi lambda, tức là sang cạnh kế tiếp.
- **Dòng 235.** `if (all || hops.isEmpty()) {`: Cần mọi đường ngắn nhất thì nhớ hết các cách tới, cần một đường thì nhớ một cách.

### `ShortestPaths.ShortestPaths`

```java 32
private ShortestPaths() {}
```

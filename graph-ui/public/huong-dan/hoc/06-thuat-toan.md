# Trang 6. Cấu trúc dữ liệu và thuật toán đồ thị

Trang 5 đã cất được cạnh **An quen Bình** xuống đĩa. Trang này trả lời câu hỏi tiếp theo: có cả một mạng người quen rồi thì **tính được gì** từ nó, và tính thế nào cho nhanh mà vẫn đúng.

Ví dụ xuyên suốt vẫn là bốn người:

```text
Dung ──quen──> An ──quen──> Bình ──quen──> Chi
```

| Câu hỏi đời thường | Thuật toán | Mục |
|---|---|---|
| Dung muốn làm quen Chi thì phải qua mấy người? | Duyệt theo chiều rộng (BFS) | 3, 4 |
| Đường nào ít tốn nhất, khi mỗi bước tốn khác nhau? | Dijkstra | 5 |
| Ai là người quan trọng nhất? | PageRank, HITS | 6 |
| Ai quan trọng **đối với riêng An**? | PageRank cá nhân | 6 |
| Mạng này có mấy cụm rời nhau? | Thành phần liên thông | 7 |
| Có vòng tròn nào không: A nợ B, B nợ C, C nợ A? | Thành phần liên thông mạnh, tìm vòng | 7 |
| Ai với ai thành hội? | Tam giác, Louvain, Leiden | 8, 9 |
| Hai người chưa quen có nên giới thiệu không? | Hàng xóm chung, Jaccard | 8 |
| Nối tất cả bằng ít dây nhất? | Cây khung nhỏ nhất | 10 |

Dự án có 59 thuật toán: 25 thuật toán bắt đầu từ vài đỉnh (gói `algorithm/oltp`) và 34 thuật toán tính trên cả đồ thị (gói `algorithm/olap`). Học kỹ tám cái trong trang này thì đọc được phần còn lại, vì chúng dùng lại cùng những ý.

## 1. Đo độ nhanh: O lớn là gì

**Nói đơn giản.** Bạn tìm một tên trong danh sách lớp 40 người bằng cách đọc từ đầu. Trường có 4.000 người thì mất gấp 100 lần. Nhưng nếu danh sách xếp theo vần, bạn mở giữa quyển, bỏ đi một nửa, lại mở giữa: 4.000 người chỉ cần khoảng 12 lần mở.

O lớn không nói "mất mấy giây". Nó nói **khi dữ liệu tăng thì công việc tăng theo kiểu nào**.

| Ký hiệu | Dữ liệu gấp 10 thì việc | Gặp ở đâu trong dự án |
|---|---|---|
| O(1) | không đổi | Hỏi `HashMap`, đọc `start[v]` |
| O(log n) | thêm một chút | Tìm một khóa trong RocksDB, thêm vào `PriorityQueue` |
| O(n) | gấp 10 | Đếm mọi đỉnh không có chỉ mục |
| O(n log n) | hơn 10 lần một chút | Sắp xếp |
| O(V + E) | gấp 10 nếu cả đỉnh lẫn cạnh gấp 10 | BFS, tìm cụm, một vòng PageRank |
| O(n²) | gấp 100 | So từng cặp đỉnh |
| O(2ⁿ) | không tính nổi | Thử mọi đường đi có thể có |

`V` là số đỉnh, `E` là số cạnh.

Có hai điều người mới hay bỏ qua:

1. **Bộ nhớ cũng có O lớn.** Một bảng "ai quen ai" gồm n × n ô với 1 triệu người là một nghìn tỷ ô. Dù chỉ tính trong một phút cũng không có máy nào chứa nổi.
2. **Hằng số vẫn đáng kể.** Hai cách cùng O(V + E) có thể nhanh chậm khác nhau 10 lần, chỉ vì một cách đọc bộ nhớ liền mạch còn cách kia nhảy lung tung. Mục 2 nói đúng chuyện này.

> **Hay nhầm.** O(n²) không phải lúc nào cũng tệ. Với 30 phần tử thì cách nào cũng xong ngay. Hãy hỏi "n lớn nhất là bao nhiêu" trước khi viết cách phức tạp.

## 2. Cất đồ thị trong bộ nhớ: CSR

**Nói đơn giản.** Có hai cách ghi danh bạ người quen:

- Mỗi người một tờ giấy riêng, cất rải rác khắp nhà. Muốn xem hết thì phải chạy đi tìm từng tờ.
- Một cuộn giấy dài, ghi liền người quen của An, rồi của Bình, rồi của Chi. Kèm một mục lục: "phần của Bình bắt đầu ở dòng 1".

Cách thứ hai tên là **CSR** (Compressed Sparse Row, hàng thưa nén). Mã thật chỉ là ba mảng:

```java
// algorithm/olap/engine/AdjacencyArray.java
/**
 * Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh {@code v} nằm liền nhau
 * trong {@code to}, từ {@code start[v]} tới ngay trước {@code start[v + 1]}.
 *
 * @param weight trọng số của từng cạnh, cùng vị trí với {@code to}; null nếu không cần
 */
public record AdjacencyArray(int[] start, int[] to, double[] weight) {
```

Đánh số bốn người theo thứ tự An 0, Bình 1, Chi 2, Dung 3. Hướng đi ra của họ trở thành:

```text
vị trí      0   1   2   3   4
start     [ 0 , 1 , 2 , 2 , 3 ]
              │   │   │   └── Dung: từ 2 tới trước 3
              │   │   └────── Chi : từ 2 tới trước 2, tức là không quen ai
to        [ 1 , 2 , 0 ]
            │   │   └── Dung quen An (0)
            │   └────── Bình quen Chi (2)
            └────────── An quen Bình (1)
```

`start` có thừa một ô ở cuối. Nhờ ô thừa đó, "hàng xóm của v nằm từ `start[v]` tới ngay trước `start[v + 1]`" đúng cho mọi đỉnh, không phải viết riêng cho đỉnh cuối.

Tạo ra nó bằng ba bước, gọi là **sắp xếp đếm**:

```java
// algorithm/olap/engine/AdjacencyArray.java
public static AdjacencyArray of(int vertices, int count, int[] from, int[] to, double[] weight) {
    int[] start = new int[vertices + 1];
    for (int i = 0; i < count; i++) {
        start[from[i] + 1]++;
    }
    for (int v = 0; v < vertices; v++) {
        start[v + 1] += start[v];
    }
    int[] next = Arrays.copyOf(start, vertices);
    int[] sorted = new int[count];
    double[] weights = weight == null ? null : new double[count];
    for (int i = 0; i < count; i++) {
        int at = next[from[i]]++;
        sorted[at] = to[i];
        if (weights != null) {
            weights[at] = weight[i];
        }
    }
    return new AdjacencyArray(start, sorted, weights);
}
```

1. Vòng `for` đầu đếm mỗi đỉnh có mấy cạnh, ghi lệch sang phải một ô.
2. Vòng thứ hai cộng dồn, biến "mấy cạnh" thành "bắt đầu từ đâu".
3. Vòng cuối đặt từng cạnh vào chỗ. `next[v]` là chỗ trống tiếp theo của đỉnh `v`.

Sắp xếp thông thường mất O(E log E). Cách này chỉ O(V + E), vì ta biết trước khóa là số nguyên từ 0 tới V − 1.

**So với `Map<String, List<String>>`:**

| | `Map` và `List` | CSR |
|---|---|---|
| Bộ nhớ cho một cạnh | vài chục byte: đối tượng, con trỏ | 4 byte cho một `int` |
| Đọc hết hàng xóm | nhảy theo con trỏ | đọc liền một đoạn, bộ đệm của CPU nạp sẵn được |
| Thêm một cạnh | dễ | phải dựng lại |
| Hợp với | dữ liệu hay đổi | nạp một lần rồi tính nhiều vòng |

Vì vậy dự án dùng cả hai: RocksDB giữ dữ liệu hay đổi, CSR chỉ dựng lên trong lúc chạy một thuật toán rồi bỏ.

```java
// Tự gõ: DanhBa.java
import java.util.Arrays;

public class DanhBa {
    static final String[] TEN = {"An", "Bình", "Chi", "Dung"};

    public static void main(String[] args) {
        int[] tu = {3, 0, 1};
        int[] toi = {0, 1, 2};
        int[] start = new int[TEN.length + 1];
        for (int dinh : tu) start[dinh + 1]++;
        System.out.println("Đếm    : " + Arrays.toString(start));
        for (int v = 0; v < TEN.length; v++) start[v + 1] += start[v];
        System.out.println("Cộng dồn: " + Arrays.toString(start));

        int[] trong = Arrays.copyOf(start, TEN.length);
        int[] to = new int[tu.length];
        for (int i = 0; i < tu.length; i++) to[trong[tu[i]]++] = toi[i];
        System.out.println("to     : " + Arrays.toString(to));

        for (int v = 0; v < TEN.length; v++) {
            System.out.print(TEN[v] + " quen:");
            for (int i = start[v]; i < start[v + 1]; i++) System.out.print(" " + TEN[to[i]]);
            System.out.println();
        }
    }
}
```

Kết quả:

```text
Đếm    : [0, 1, 1, 0, 1]
Cộng dồn: [0, 1, 2, 2, 3]
to     : [1, 2, 0]
An quen: Bình
Bình quen: Chi
Chi quen:
Dung quen: An
```

> **Tự làm.** Đổi chỗ `tu` và `toi` rồi chạy lại. Bạn vừa có bảng "ai được ai quen", đúng việc `AlgorithmRun.read` làm khi gọi `AdjacencyArray.of` hai lần, một lần xuôi một lần ngược.

## 3. BFS: loang ra từng vòng

**Nói đơn giản.** Ném hòn đá xuống ao. Sóng chạm mọi điểm cách 1 mét trước, rồi mới tới 2 mét. Từ Dung loang ra: vòng 1 là An, vòng 2 là Bình, vòng 3 là Chi. Vòng nào chạm Chi đầu tiên thì đó là khoảng cách ngắn nhất.

Cần đúng hai thứ:

- **Hàng đợi** (`Queue`): ai tới trước được xét trước. Thay nó bằng ngăn xếp thì thành duyệt theo chiều sâu, và không còn chắc là đường ngắn nhất.
- **Tập đã gặp** (`Set`): không có nó thì hai người quen nhau sẽ làm chương trình chạy vòng mãi mãi.

```java
// Tự gõ: LoangRa.java
import java.util.*;

public class LoangRa {
    static final Map<String, List<String>> QUEN = Map.of(
            "Dung", List.of("An"), "An", List.of("Bình"), "Bình", List.of("Chi"), "Chi", List.of());

    static List<String> duong(String dau, String cuoi) {
        Map<String, String> truoc = new HashMap<>();
        truoc.put(dau, null);
        Queue<String> cho = new ArrayDeque<>(List.of(dau));
        while (!cho.isEmpty()) {
            String nguoi = cho.poll();
            if (nguoi.equals(cuoi)) {
                LinkedList<String> duong = new LinkedList<>();
                for (String at = cuoi; at != null; at = truoc.get(at)) duong.addFirst(at);
                return duong;
            }
            for (String ban : QUEN.get(nguoi)) {
                if (truoc.containsKey(ban)) continue;
                truoc.put(ban, nguoi);
                cho.add(ban);
            }
        }
        return List.of();
    }

    public static void main(String[] args) {
        System.out.println(duong("Dung", "Chi"));
        System.out.println(duong("Chi", "Dung"));
    }
}
```

Kết quả:

```text
[Dung, An, Bình, Chi]
[]
```

Dòng thứ hai rỗng vì cạnh có chiều: Chi không quen ai. Bảng `truoc` làm hai việc cùng lúc: đánh dấu đã gặp, và nhớ đi từ đâu tới để lần ngược lại đường.

**Trong dự án**, `GraphWalker` là người đi bộ dùng chung cho các thuật toán bắt đầu từ vài đỉnh. Ngoài việc đi, nó còn nhớ những chỗ đã đọc và chặn việc quá lớn:

```java
// algorithm/oltp/engine/GraphWalker.java
private void count(Place place, Near near) {
    most += near.edges.size() + 1;
    if (most <= capacity) {
        return;
    }
    if (met == null) {
        met = new HashSet<>();
        seen.forEach(this::meet);
    } else {
        meet(place, near);
    }
    if (met.size() > capacity) {
        throw bad("Đã gặp hơn %d đỉnh, là giới hạn capacity. Hãy giảm số bước hoặc tăng giới hạn này", capacity);
    }
}
```

Đọc kỹ sẽ thấy một mẹo hay. Đếm số đỉnh **khác nhau** thì phải giữ một `Set`, tốn bộ nhớ. Nhưng số đỉnh khác nhau không bao giờ nhiều hơn số cạnh đã xem cộng số lần đi. Vậy chỉ cần một biến `long most`. Khi `most` còn nhỏ hơn giới hạn thì chắc chắn chưa vượt, khỏi cần `Set`. Đại đa số câu hỏi không bao giờ phải tạo `Set` đó.

## 4. BFS từ hai đầu

**Nói đơn giản.** Hai người lạc nhau trong rừng. Một người đứng yên, một người đi tìm thì phải lùng một vòng tròn lớn. Cả hai cùng đi thì mỗi người chỉ lùng một vòng nhỏ.

Tính thử. Mỗi người quen 100 người, hai người cách nhau 4 bước:

| Cách | Số người phải xét |
|---|---|
| Từ một đầu | 100⁴ = 100.000.000 |
| Từ hai đầu, mỗi bên 2 bước | 100² + 100² = 20.000 |

Ít hơn 5.000 lần, chỉ nhờ đổi cách nghĩ. Mã thật:

```java
// execution/traversal/ShortestPaths.java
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
```

Đọc từng dòng:

- `start.front` và `end.front` là mép sóng của hai bên.
- `near` là bên có mép sóng **nhỏ hơn**, và chỉ bên đó đi tiếp. Nếu một đầu là người nổi tiếng quen cả vạn người, vòng lặp tự động đi từ đầu kia.
- `far.back::containsKey` hỏi "bên kia đã tới đây chưa". Có thì đã gặp nhau.
- Một bên hết đường (`front.isEmpty()`) là chắc chắn không có đường, dừng ngay.

Bên cuối đi **ngược chiều cạnh**. Đó là lý do trang 5 phải cất mỗi cạnh hai dòng: không có bảng IN thì không đi ngược được, và cách này không dùng được.

> **Tự làm.** Trên màn hình, mở đồ thị `hoc_tap`, chạy câu
> `MATCH p = shortestPath((a:người {tên: 'Dung'})-[:quen*..5]->(b:người {tên: 'Chi'})) RETURN length(p)`. Kết quả là 3.

## 5. Dijkstra: khi mỗi bước tốn khác nhau

**Nói đơn giản.** Từ nhà tới trường có đường tắt qua dốc mất 10 phút, và đường vòng gồm hai đoạn 3 phút. BFS chọn đường tắt vì ít đoạn hơn. Dijkstra cộng số phút, nên chọn đường vòng.

Ý chính: luôn xét tiếp nơi **gần nhất trong những nơi chưa chốt**. Mọi đoạn đường đều không âm, nên không còn cách nào tới nơi đó rẻ hơn nữa, có thể chốt luôn.

"Luôn lấy cái nhỏ nhất ra" chính là việc của **hàng đợi ưu tiên** (`PriorityQueue`). Bên trong nó là một cây xếp trong mảng, thêm hay lấy đều O(log n).

```java
// algorithm/oltp/WeightedPaths.java
private static void spread(
        GraphWalker graphWalker,
        Object source,
        TraversalStep traversalStep,
        String weight,
        Map<Object, Edge> via,
        BiPredicate<Object, Double> reached) {
    PriorityQueue<Arrival> waiting = new PriorityQueue<>(
            Comparator.comparingDouble(Arrival::distance).thenComparingLong(Arrival::order));
    Map<Object, Double> best = new HashMap<>();
    Set<Object> done = new HashSet<>();
    long order = 0;
    waiting.add(new Arrival(source, 0, null, order));
    while (!waiting.isEmpty()) {
        Arrival now = waiting.poll();
        graphWalker.step();
        if (!done.add(now.vertex)) {
            continue;
        }
        if (now.via != null) {
            via.put(now.vertex, now.via);
        }
        if (!reached.test(now.vertex, now.distance)) {
            return;
        }
        for (Edge edge : graphWalker.edges(now.vertex, traversalStep)) {
            Object other = edge.other(now.vertex);
            double distance = now.distance + weight(edge, weight);
            if (done.contains(other) || distance >= best.getOrDefault(other, Double.POSITIVE_INFINITY)) {
                continue;
            }
            best.put(other, distance);
            waiting.add(new Arrival(other, distance, edge, ++order));
        }
    }
}

```

Bốn chi tiết đáng học:

1. **`if (!done.add(now.vertex)) continue;`** `PriorityQueue` của Java không sửa được phần tử nằm bên trong. Khi tìm ra cách rẻ hơn, ta cứ thêm một `Arrival` mới; cái cũ đắt hơn sẽ ra sau và bị bỏ qua ở dòng này.
2. **`thenComparingLong(Arrival::order)`** Hai cách tốn bằng nhau thì cách tìm thấy trước thắng. Không có dòng này, hai lần chạy có thể cho hai đường khác nhau, và kiểm thử lúc đúng lúc sai.
3. **`reached.test(...)`** trả về `false` thì dừng. Tìm tới một đích và tìm tới mọi đích dùng chung một hàm.
4. **`check(weight >= 0, …)`** Có trọng số âm thì câu "chốt luôn" không còn đúng. Dự án báo lỗi rõ ràng thay vì lặng lẽ trả về đáp án sai.

```java
// Tự gõ: DuongReNhat.java
import java.util.*;

public class DuongReNhat {
    record Doan(String toi, int phut) {
    }

    record Cho(String noi, int phut) {
    }

    static final Map<String, List<Doan>> DUONG = Map.of(
            "Dung", List.of(new Doan("Chi", 10), new Doan("An", 3)),
            "An", List.of(new Doan("Bình", 2)),
            "Bình", List.of(new Doan("Chi", 1)),
            "Chi", List.of());

    public static void main(String[] args) {
        PriorityQueue<Cho> cho = new PriorityQueue<>(Comparator.comparingInt(Cho::phut));
        Set<String> chot = new HashSet<>();
        cho.add(new Cho("Dung", 0));
        while (!cho.isEmpty()) {
            Cho gan = cho.poll();
            if (!chot.add(gan.noi())) {
                System.out.println("  bỏ qua " + gan.noi() + " " + gan.phut() + " phút, đã có cách rẻ hơn");
                continue;
            }
            System.out.println("chốt " + gan.noi() + ": " + gan.phut() + " phút");
            for (Doan doan : DUONG.get(gan.noi())) cho.add(new Cho(doan.toi(), gan.phut() + doan.phut()));
        }
    }
}
```

Kết quả:

```text
chốt Dung: 0 phút
chốt An: 3 phút
chốt Bình: 5 phút
chốt Chi: 6 phút
  bỏ qua Chi 10 phút, đã có cách rẻ hơn
```

Độ phức tạp: mỗi cạnh có thể vào hàng đợi một lần, nên O(E log E) thời gian và O(E) bộ nhớ.

## 6. PageRank: ai quan trọng

**Nói đơn giản.** Một người được nhiều người nhắc tới thì quan trọng. Được **người quan trọng** nhắc tới thì càng quan trọng. Nghe như vòng luẩn quẩn: muốn biết điểm của Bình phải biết điểm của An trước.

Cách gỡ: cho mọi người điểm bằng nhau, rồi mỗi vòng chia lại điểm. Sau vài chục vòng, điểm gần như không đổi nữa. Dừng ở đó.

Hình dung khác, đúng với mã hơn: một người đi dạo ngẫu nhiên.

- Với xác suất 0,85 (`damping`) thì đi tiếp theo một cạnh ngẫu nhiên.
- Với xác suất 0,15 thì chán, nhảy tới một người bất kỳ.
- Tới người không quen ai (Chi) thì cũng phải nhảy.

Điểm của một đỉnh là **tỉ lệ thời gian người đi dạo đứng ở đó**. Vì là tỉ lệ nên cộng lại luôn bằng 1.

```java
// algorithm/olap/centrality/PageRank.java
private static AlgorithmOutcome spread(
        AlgorithmRun algorithmRun, InMemoryGraph inMemoryGraph, double[] home, String prefix) {
    double damping = algorithmRun.algorithmParameters.real(prefix + ".damping", 0.85, 1);
    double enough = algorithmRun.algorithmParameters.real(prefix + ".diff_threshold", 0.00001, 1);
    int size = inMemoryGraph.size();
    int[] from = inMemoryGraph.in.to();
    double[] rank = home.clone();
    double[] share = new double[size];
    double[] next = new double[size];
    double change = Double.MAX_VALUE;
    int step = 0;
    while (step < algorithmRun.maxStep() && change > enough) {
        double[] now = rank;
        double[] then = next;
        algorithmRun.each(
                size, v -> share[v] = inMemoryGraph.out.degree(v) == 0 ? 0 : now[v] / inMemoryGraph.out.degree(v));
        double stuck = algorithmRun.sum(size, v -> inMemoryGraph.out.degree(v) == 0 ? now[v] : 0);
        algorithmRun.each(size, v -> {
            double coming = 0;
            for (int i = inMemoryGraph.in.start()[v]; i < inMemoryGraph.in.start()[v + 1]; i++) {
                coming += share[from[i]];
            }
            then[v] = damping * coming + (1 - damping + damping * stuck) * home[v];
        });
        change = algorithmRun.sum(size, v -> Math.abs(then[v] - now[v]));
        rank = then;
        next = now;
        algorithmRun.progress(++step, algorithmRun.maxStep());
    }
    return AlgorithmOutcome.scores(inMemoryGraph, rank).with("steps", step).with("converged", change <= enough);
}
```

- `share[v]`: điểm của `v` chia đều cho những người `v` quen.
- `stuck`: tổng điểm đang kẹt ở những người không quen ai. Quên phần này là lỗi kinh điển: mỗi vòng điểm rò đi một ít, và tổng không còn bằng 1.
- `then[v]`: điểm mới, gồm phần nhận từ người khác cộng phần do nhảy tới.
- `change`: tổng thay đổi. Nhỏ hơn `enough` thì dừng.
- `rank = then; next = now;` đổi chỗ hai mảng thay vì tạo mảng mới mỗi vòng.

**PageRank cá nhân** (`ppr`) dùng lại nguyên hàm này. Chỉ khác mảng `home`: thay vì chia đều cho mọi người, đặt 1 vào đúng một người. Người đi dạo chán thì luôn quay về An, nên điểm nói lên ai gần An. So hai hàm `global` và `personal` trong `PageRank.java`: mỗi hàm chỉ vài dòng. Đó là lợi ích của việc tìm đúng chỗ khác nhau giữa hai bài toán.

**HITS** cho mỗi người hai điểm: *nguồn tin tốt* khi được nhiều người chỉ đường tốt trỏ tới, và *người chỉ đường tốt* khi trỏ tới nhiều nguồn tin tốt. Vẫn là lặp cho tới khi hết đổi.

```java
// Tự gõ: DiemQuanTrong.java
import java.util.Arrays;
import java.util.Locale;

public class DiemQuanTrong {
    public static void main(String[] args) {
        String[] ten = {"An", "Bình", "Chi", "Dung"};
        int[][] quen = {{1}, {2}, {}, {0}};
        int n = ten.length;
        double[] diem = new double[n];
        Arrays.fill(diem, 1.0 / n);
        int vong = 0;
        double doi = 1;
        while (doi > 1e-9) {
            double[] moi = new double[n];
            double ket = 0;
            for (int v = 0; v < n; v++) {
                if (quen[v].length == 0) ket += diem[v];
                for (int ban : quen[v]) moi[ban] += 0.85 * diem[v] / quen[v].length;
            }
            doi = 0;
            for (int v = 0; v < n; v++) {
                moi[v] += (0.15 + 0.85 * ket) / n;
                doi += Math.abs(moi[v] - diem[v]);
            }
            diem = moi;
            vong++;
        }
        System.out.println("Số vòng: " + vong);
        for (int v = 0; v < n; v++) System.out.println(ten[v] + " " + String.format(Locale.ROOT, "%.6f", diem[v]));
        System.out.println("Tổng: " + String.format(Locale.ROOT, "%.6f", Arrays.stream(diem).sum()));
    }
}
```

Kết quả:

```text
Số vòng: 35
An 0.214888
Bình 0.298811
Chi 0.370145
Dung 0.116156
Tổng: 1.000000
```

Mình đã chạy `pagerank` trên đồ thị `hoc_tap` của máy chủ thật với cùng ngưỡng dừng. Máy chủ cũng dừng sau 35 vòng và trả về Chi 0,370145, Bình 0,298811, An 0,214888, Dung 0,116156. Chương trình ba chục dòng của bạn và máy chủ ra **cùng một đáp án**.

> **Hay nhầm.** Chi đứng đầu không phải vì "ở cuối". Chi nhận trọn điểm của Bình, Bình nhận trọn điểm của An. Điểm dồn dần theo dòng chảy.

## 7. Tìm cụm

### Liên thông yếu: hợp nhất nhóm (union-find)

**Nói đơn giản.** Mỗi người lúc đầu là một nhóm, tự làm nhóm trưởng. Nghe tin "An quen Bình" thì hỏi trưởng nhóm của An là ai, của Bình là ai, rồi cho một trưởng nhận người kia làm cấp trên. Nghe hết tin thì ai chung trưởng là chung cụm.

```java
// algorithm/olap/engine/UnionFind.java
public static int root(int[] parent, int vertex) {
    int at = vertex;
    while (parent[at] != at) {
        parent[at] = parent[parent[at]];
        at = parent[at];
    }
    return at;
}
```

Dòng `parent[vertex] = parent[parent[vertex]]` là **nén đường**: mỗi lần đi hỏi trưởng, tiện tay nối mình lên thẳng cấp trên của cấp trên. Lần sau hỏi sẽ nhanh hơn. Nhờ nó, trên thực tế mỗi lần hỏi chỉ mất một hai bước dù có hàng triệu người.

```java
// Tự gõ: TimCum.java
import java.util.Arrays;

public class TimCum {
    static int truong(int[] cha, int v) {
        while (cha[v] != v) {
            cha[v] = cha[cha[v]];
            v = cha[v];
        }
        return v;
    }

    public static void main(String[] args) {
        String[] ten = {"An", "Bình", "Chi", "Dung", "Em", "Giang"};
        int[][] quen = {{3, 0}, {0, 1}, {1, 2}, {5, 4}};
        int[] cha = new int[ten.length];
        for (int v = 0; v < cha.length; v++) cha[v] = v;
        for (int[] canh : quen) {
            int a = truong(cha, canh[0]);
            int b = truong(cha, canh[1]);
            cha[Math.max(a, b)] = Math.min(a, b);
            System.out.println(ten[canh[0]] + " quen " + ten[canh[1]] + " -> " + Arrays.toString(cha));
        }
        for (int v = 0; v < cha.length; v++) System.out.println(ten[v] + " thuộc nhóm của " + ten[truong(cha, v)]);
    }
}
```

Kết quả:

```text
Dung quen An -> [0, 1, 2, 0, 4, 5]
An quen Bình -> [0, 0, 2, 0, 4, 5]
Bình quen Chi -> [0, 0, 0, 0, 4, 5]
Giang quen Em -> [0, 0, 0, 0, 4, 4]
An thuộc nhóm của An
Bình thuộc nhóm của An
Chi thuộc nhóm của An
Dung thuộc nhóm của An
Em thuộc nhóm của Em
Giang thuộc nhóm của Em
```

`Math.min` cho số nhỏ làm trưởng. Nhờ vậy nhóm nào cũng mang số của người đứng đầu danh sách, chạy lại luôn ra tên nhóm như cũ.

### Liên thông mạnh: Tarjan không đệ quy

Hai người cùng phần **mạnh** khi đi theo chiều mũi tên từ người này tới được người kia **và ngược lại**. Phần nào có từ hai người trở lên thì chắc chắn chứa một vòng, ví dụ một vòng chuyển tiền.

Sách giáo khoa viết Tarjan bằng đệ quy, ngắn và đẹp. Dự án viết bằng vòng lặp và tự quản lý mảng `path`. Lý do nằm trong Javadoc của `strong`:

```java
// algorithm/olap/community/Components.java
/** Chia đồ thị thành các phần rời nhau. */
@Component
class Components implements GlobalAlgorithm.Group {
    @Override
    public Map<String, GlobalAlgorithm> algorithms() {
        return Map.of("wcc", Components::weak, "scc", Components::strong);
```

Mỗi lần gọi hàm chiếm một khung trên ngăn xếp của luồng (trang 2). Một chuỗi một triệu người, người này quen người kia, nghĩa là một triệu lời gọi lồng nhau, và Java ném `StackOverflowError`. Mảng thì nằm trên heap, dài bao nhiêu cũng được.

> **Bài học.** Khi chuyển đệ quy thành vòng lặp, hãy tự hỏi: khung ngăn xếp đang nhớ giúp mình cái gì? Ở đây là hai thứ, đang đứng ở đỉnh nào (`path`) và đã xem tới hàng xóm thứ mấy (`next`).

## 8. Tam giác, hàng xóm chung, độ giống nhau

**Nói đơn giản.** An quen Bình, Bình quen Chi, An cũng quen Chi: một tam giác. Mạng nào nhiều tam giác thì gắn chặt, như một lớp học. Mạng toàn đường thẳng thì lỏng, như những người gặp nhau trên tàu.

Cách ngây thơ: với mỗi người, xét mọi cặp bạn. Người nổi tiếng quen một triệu người thì có gần 500 tỷ cặp.

Dự án làm khác:

```java
// algorithm/olap/community/Triangles.java
/**
 * Mỗi cạnh chỉ xét theo hướng từ đỉnh ít hàng xóm sang đỉnh nhiều hàng xóm hơn, nên mỗi tam giác gặp đúng một lần,
 * và đỉnh có rất nhiều hàng xóm không làm chậm việc này.
 */
public static long[] triangles(AlgorithmRun algorithmRun, AdjacencyArray adjacencyArray) {
```

Mỗi cạnh chỉ giữ một chiều, từ đỉnh **ít bạn** sang đỉnh **nhiều bạn**. Người nổi tiếng quen rất nhiều người ít bạn, nhưng theo quy tắc này hầu hết các cạnh đó đi *vào* họ chứ không đi ra. Danh sách phải duyệt của họ thành ngắn. Người ta chứng minh được tổng công việc chỉ còn O(E × √E).

Sau đó đếm phần chung của hai danh sách **đã sắp xếp** bằng hai ngón tay: bên nào nhỏ hơn thì nhích bên đó.

```java
// algorithm/olap/community/Triangles.java
while (a < start[v + 1] && b < start[other + 1]) {
    if (to[a] == to[b]) {
        triangles.incrementAndGet(v);
        triangles.incrementAndGet(other);
        triangles.incrementAndGet(to[a]);
        a++;
        b++;
    } else if (to[a] < to[b]) {
        a++;
    } else {
        b++;
    }
}
```

**Hàng xóm chung** và **Jaccard** cũng là chuyện phần chung:

```text
Jaccard(A, B) = số bạn chung / số bạn của A hoặc B
```

An có bạn {Bình, Dung}, Chi có bạn {Bình}. Bạn chung là 1 người, gộp lại là 2 người, nên độ giống là 0,5. Chia cho phần gộp lại để người quen cả thế giới không tự nhiên thành giống tất cả mọi người.

Đọc hàm `similar`: nó không so với từng đỉnh. Nó đi từ An sang các bạn, rồi sang bạn của bạn, và cộng 1 cho mỗi nơi tới. Người nào không có bạn chung thì không bao giờ bị động tới. **Đi theo cạnh thay vì thử từng cặp** là mẹo quan trọng nhất của thuật toán đồ thị.

## 9. Louvain và Leiden: chia hội

**Nói đơn giản.** Trong một buổi tiệc, ai cũng đứng cạnh người mình hay nói chuyện. Chia nhóm tốt là khi trong nhóm nói nhiều hơn hẳn so với đứng bừa. Con số đo điều đó tên là **modularity**.

Louvain lặp hai việc:

1. **Chuyển chỗ.** Xét từng người: sang nhóm nào của bạn mình thì modularity tăng nhiều nhất? Sang nhóm đó. Lặp tới khi không ai muốn chuyển.
2. **Gộp.** Mỗi nhóm thành một "siêu đỉnh", cạnh giữa hai nhóm cộng trọng số lại. Quay về việc 1 trên đồ thị nhỏ hơn.

Tính lợi ích khi chuyển mà không phải tính lại modularity của cả đồ thị:

```java
// algorithm/olap/community/Louvain.java
double lose = resolution * strength[v] / total;
double stay = shared[old] - lose * all[old];
double most = stay;
int best = old;
for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
    int other = group[adjacencyArray.to()[i]];
    double gain = shared[other] - lose * all[other];
    if (gain > most || gain == most && best != old && other < best) {
        most = gain;
        best = other;
    }
}
for (int i = adjacencyArray.start()[v]; i < adjacencyArray.start()[v + 1]; i++) {
    shared[group[adjacencyArray.to()[i]]] = 0;
}
all[best] += strength[v];
group[v] = best;
gained += 2 * (most - stay) / total;
```

- `shared[g]` là tổng trọng số cạnh từ `v` tới nhóm `g`.
- `lose * all[g]` là số cạnh **chờ đợi được** nếu nối bừa.
- Hiệu hai số là cái được khi ở nhóm `g`. Chỉ cần nhìn quanh `v`, không cần nhìn cả đồ thị.
- Vòng `for` thứ hai trả `shared` về 0 **chỉ ở những ô đã dùng**. Xóa cả mảng sẽ biến O(E) thành O(V × V).

Louvain có một tật: đã gộp thì không tách ra được, nên có khi để lại một nhóm mà bên trong không còn dính nhau. **Leiden** thêm một bước xem lại ở giữa. Phần mở đầu của `Louvain.java` giải thích bằng đúng hai câu, đáng đọc.

> Đây là thuật toán **tham lam**: mỗi bước chọn cái tốt nhất trước mắt. Nó không đảm bảo cách chia tốt nhất có thể, vì tìm cách tốt nhất là bài toán không ai giải nhanh được. Biết khi nào nên chấp nhận "đủ tốt" cũng là một kỹ năng.

## 10. Cây khung và vòng

**Cây khung nhỏ nhất** (`minimum_spanning_tree`): nối mọi điểm với tổng chi phí nhỏ nhất, không có vòng thừa. Hình dung kéo điện cho một làng. Ý của Kruskal: xếp dây từ rẻ tới đắt, lấy từng dây, bỏ dây nào nối hai nhà đã thông nhau. "Đã thông nhau chưa" chính là union-find ở mục 7. Một viên gạch, hai công trình.

**Tìm vòng** (`cycle_detection`, `rings`): đi theo cạnh mà quay về được chỗ cũ. Rất có ích khi tìm vòng chuyển tiền. Số vòng trong một đồ thị có thể nhiều khủng khiếp, nên luôn phải kèm giới hạn độ dài và số kết quả.

> **Tự làm.** Mở lớp tính cây khung (tìm `"minimum_spanning_tree"` trong dự án bằng Ctrl+Shift+F). Nó có dùng lại `Components.root` không?

## 11. Chia việc cho nhiều lõi mà đáp án không đổi

**Nói đơn giản.** Bốn người đếm phiếu. Chia sẵn mỗi người một phần tư thì người nhanh ngồi chờ người chậm. Tốt hơn: để phiếu thành nhiều xấp nhỏ, ai xong thì lấy xấp tiếp theo.

```java
// algorithm/olap/engine/AlgorithmRun.java
public void share(int size, IntConsumer work) {
    AtomicInteger next = new AtomicInteger();
    Runnable worker = () -> {
        for (int i = next.getAndIncrement(); i < size; i = next.getAndIncrement()) {
            alive();
            work.accept(i);
        }
    };
```

`next.getAndIncrement()` là hành động "lấy xấp tiếp theo". `AtomicInteger` (trang 2) đảm bảo không có hai luồng nào nhận cùng một số.

Còn một cái bẫy ít người biết. Với số thực, **thứ tự cộng làm đổi kết quả**:

```java
// Tự gõ: CongSoThuc.java
public class CongSoThuc {
    public static void main(String[] args) {
        double[] so = {1e16, 1, -1e16, 1};
        double xuoi = 0;
        for (double x : so) xuoi += x;
        double theoCap = (so[0] + so[2]) + (so[1] + so[3]);
        System.out.println("Cộng từ trái sang: " + xuoi);
        System.out.println("Cộng theo cặp    : " + theoCap);
    }
}
```

Kết quả:

```text
Cộng từ trái sang: 1.0
Cộng theo cặp    : 2.0
```

`double` chỉ giữ được khoảng 16 chữ số. `1e16 + 1` không còn chỗ cho số 1, nên số 1 biến mất.

Nếu mỗi luồng cộng dồn phần của mình thì máy 4 lõi và máy 16 lõi ra hai điểm PageRank hơi khác nhau. Không ai kiểm thử nổi thứ như vậy. Cách của dự án:

```java
// algorithm/olap/engine/AlgorithmRun.java
/** Cộng theo từng khúc cố định rồi mới cộng các khúc, nên dùng bao nhiêu luồng cũng ra đúng một số. */
public double sum(int size, IntToDoubleFunction value) {
    double[] parts = new double[Math.ceilDiv(size, CHUNK)];
    share(parts.length, chunk -> {
        double sum = 0;
        for (int i = chunk * CHUNK; i < Math.min(size, (chunk + 1) * CHUNK); i++) {
            sum += value.applyAsDouble(i);
        }
        parts[chunk] = sum;
    });
    return Arrays.stream(parts).sum();
}
```

Khúc luôn dài 1.024 phần tử, bất kể có mấy luồng. Ai cộng khúc nào không quan trọng, vì tổng của khúc đó luôn như nhau, và các khúc được cộng lại theo thứ tự cố định.

Kiểm thử canh giữ lời hứa này tên là *"ALG-4: dùng bao nhiêu luồng cũng ra đúng một kết quả, và lần sau giống lần trước"*, trong `GlobalAlgorithmsTest`. Nó chạy gần hai chục thuật toán với số luồng khác nhau rồi so từng con số.

## 12. Không làm sập máy

Thuật toán đúng mà ăn hết bộ nhớ thì cả máy chủ chết theo. Trước khi nạp đồ thị, `AlgorithmRun` ước lượng và **giữ chỗ trước**:

```java
// algorithm/olap/engine/AlgorithmRun.java
long vertices = view.countVertices(List.of());
long edges = view.countEdges(List.of());
check(vertices <= MOST && edges <= MOST, "Đồ thị quá lớn: tối đa %d đỉnh và %d cạnh", MOST, MOST);
reserve(vertices * (PER_VERTEX + PER_VERTEX_AND_THREAD * threads) + edges * PER_EDGE);
return new GraphLoader(this, view, cypherFilter, (int) vertices, (int) edges)
        .load(weight, conditions);
```

Không đủ chỗ thì báo lỗi ngay, chưa tốn gì. Hai việc khác cũng đáng chép về:

- `alive()` được gọi đều trong mọi vòng lặp dài. Người dùng bấm **Hủy** là dừng được. Một vòng lặp không hỏi `alive()` là một vòng lặp không ai dừng nổi.
- `close()` luôn chạy nhờ `try-with-resources` (trang 1), trả lại chỗ đã giữ và tắt các luồng, kể cả khi có lỗi.

## 13. Làm sao biết thuật toán đúng

Nhìn kết quả thấy "có vẻ hợp lý" thì chưa đủ. Dự án dùng năm cách, bạn có thể áp dụng cho bất kỳ thuật toán nào:

| Cách | Ví dụ trong dự án |
|---|---|
| **Tính bằng đường khác** | PageRank lặp nhiều vòng; kiểm thử giải thẳng **hệ phương trình** rồi so, sai lệch dưới 0,0000001 |
| **Thử với cách chậm mà chắc đúng** | So với cách ngây thơ trên đồ thị nhỏ sinh ngẫu nhiên |
| **Kiểm tra tính chất** | Tổng điểm bằng 1; đường tìm được phải là những cạnh có thật |
| **Chạy lại phải giống** | "ALG-4" ở mục 11 |
| **Trường hợp kỳ quặc** | Đồ thị rỗng, cạnh nối với chính mình, nhiều cạnh giữa hai đỉnh, đỉnh không có đường ra |

```java
// algorithm/olap/GlobalAlgorithmsTest.java
@DisplayName("PageRank và PageRank cá nhân bằng nghiệm của hệ phương trình")
void pageRank() {
    each(one -> {
        for (int source : new int[] {-1, random.nextInt(one.size)}) {
            double damping = 0.5 + random.nextInt(5) / 10.0;
            String name = source < 0 ? "pagerank" : "ppr";
            Answer answer = run(
                    name,
                    one,
                    name + ".damping",
                    damping,
                    name + ".diff_threshold",
                    1e-12,
                    "compute.max_step",
                    1000,
                    "ppr.source",
                    one.id(Math.max(0, source)));
            double[] home = new double[one.size];
            if (source < 0) {
                Arrays.fill(home, 1.0 / one.size);
            } else {
                home[source] = 1;
            }
            // (I - M) r = (1 - damping) home, trong đó M là bước đi theo cạnh hoặc nhảy khi hết đường.
```

Để ý dòng chú thích cuối: đó là công thức toán của bài toán. Mã chính **lặp**, mã kiểm thử **giải phương trình**. Hai con đường chẳng liên quan gì tới nhau mà gặp nhau ở cùng đáp án, nên rất khó cùng sai một kiểu.

> **Hay nhầm.** Chép đáp án chương trình in ra vào kiểm thử rồi gọi là "đã kiểm thử". Kiểm thử như vậy chỉ chứng minh chương trình **không đổi**, không chứng minh nó đúng.

Chạy thử:

```text
cd graph-server
mvn test -Dtest=GlobalAlgorithmsTest
```

## 14. Chọn cấu trúc dữ liệu

| Cần | Dùng | Vì |
|---|---|---|
| Ai tới trước xét trước | `ArrayDeque` | Thêm và lấy ở hai đầu đều O(1) |
| Luôn lấy cái nhỏ nhất | `PriorityQueue` | O(log n) |
| "Đã gặp chưa" với `String`, `Object` | `HashSet` | O(1) |
| "Đã gặp chưa" với số từ 0 tới n | `BitSet` hoặc mảng | Mỗi số một bit |
| Giữ thứ tự thêm vào | `LinkedHashMap` | Kết quả ổn định giữa các lần chạy |
| Luôn xếp theo khóa | `TreeMap` | Hỏi được "từ đâu tới đâu" |
| Đồ thị không đổi, tính nhiều vòng | CSR | Liền mạch trong bộ nhớ |

## 15. Bài tập

1. Vẽ `start` và `to` cho **chiều ngược** của bốn người.
2. Thêm cạnh Chi → Dung vào `DiemQuanTrong`. Đoán trước điểm của bốn người, rồi chạy.
3. Vì sao BFS không dùng được khi mỗi cạnh có số phút khác nhau?
4. Trong `AdjacencyArray.distinct()`, vì sao phải sắp xếp trước khi bỏ phần tử trùng?
5. Một mạng có 1 triệu người và 10 triệu cạnh. `AlgorithmRun` giữ trước 400 byte cho mỗi đỉnh, 40 byte cho mỗi đỉnh và mỗi luồng, 48 byte cho mỗi cạnh. Chạy 4 luồng thì cần khoảng bao nhiêu?
6. Sửa `LoangRa` để in ra số người ở từng vòng.

### Lời giải

1. Bình được An quen, Chi được Bình quen, An được Dung quen: `start = [0, 1, 2, 3, 3]`, `to = [3, 0, 1]`.
2. Bốn người thành một vòng tròn, ai cũng nhận và cho như nhau, nên mỗi người đúng 0,25. Chương trình dừng ngay ở vòng 1 vì điểm ban đầu đã là đáp án.
3. BFS chốt nơi có ít **đoạn** nhất. Ít đoạn không có nghĩa là ít phút.
4. Sắp xếp xong thì các phần tử trùng đứng cạnh nhau, chỉ cần so với phần tử liền trước, không cần thêm `Set`.
5. 1.000.000 × (400 + 40 × 4) + 10.000.000 × 48 = 560 triệu + 480 triệu ≈ 1,04 tỷ byte, khoảng 1 GB.
6. Trước mỗi vòng, ghi lại `int dem = cho.size()`, rồi lấy ra đúng `dem` người. Những người thêm vào trong lúc đó thuộc vòng sau.

## 16. Nhớ lại nhanh

- O lớn nói về cách công việc tăng, và áp dụng cho cả bộ nhớ.
- CSR: một mảng hàng xóm liền nhau cộng một mảng mục lục.
- BFS cho ít bước nhất, Dijkstra cho ít tốn nhất và không chịu được số âm.
- Đi từ hai đầu biến 100⁴ thành 2 × 100².
- PageRank là lặp tới khi hết đổi; nhớ xử lý những đỉnh không có đường ra.
- Số thực cộng khác thứ tự thì ra khác nhau. Chia khúc cố định để đáp án không phụ thuộc số luồng.
- Kiểm thử thuật toán bằng một con đường tính **khác**, đừng bằng chính nó.

[Trang sau](07-truy-van.md): từ một dòng chữ `MATCH (a)-[:quen]->(b)` tới kết quả, máy hiểu câu hỏi thế nào.

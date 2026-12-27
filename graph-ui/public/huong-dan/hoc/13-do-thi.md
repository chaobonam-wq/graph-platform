# Trang 13. Lý thuyết đồ thị từ đầu

Bạn chưa từng học đồ thị? Trang này đủ để đọc hiểu phần còn lại của bộ tài liệu. Nó trả lời bốn câu:

1. Các từ *bậc, đường đi, chu trình, liên thông* nghĩa là gì?
2. Máy tính cất một đồ thị bằng cách nào?
3. Có dữ liệu trong tay, nên vẽ thành đỉnh và cạnh ra sao?
4. Khi nào **không** nên dùng cơ sở dữ liệu đồ thị?

Không có công thức khó. Chỉ cần giấy bút để vẽ theo.

## 1. Đỉnh và cạnh

**Đồ thị** là một tập **đỉnh** (chấm tròn) và một tập **cạnh** (đường nối hai chấm). Hết. Không liên quan gì tới đồ thị hàm số ở trường.

```text
Dung ──> An ──────> Bình
         │          │
         └──> Chi <─┘          Hà ──> Khoa
```

Sáu đỉnh, năm cạnh: Dung→An, An→Bình, Bình→Chi, An→Chi, Hà→Khoa. Ta dùng hình này cho cả trang.

| Trong đời | Đỉnh | Cạnh |
|---|---|---|
| Mạng quen biết | Người | Quen |
| Bản đồ | Ngã tư | Con đường |
| Ngân hàng | Tài khoản | Chuyển tiền |
| Trang web | Trang | Đường dẫn |
| Mã nguồn | Lớp Java | Gọi tới |

Dòng cuối không phải nói đùa: bài kiểm thử kiến trúc của dự án coi các thư mục mã nguồn là đỉnh, coi "gọi tới" là cạnh, rồi tìm vòng.

### Có chiều hay không

- **Có hướng** (*directed*): An chuyển tiền cho Bình khác Bình chuyển tiền cho An.
- **Vô hướng** (*undirected*): An là anh em của Bình thì Bình cũng là anh em của An.

Trong dự án, **cạnh nào cũng có chiều**. Muốn hỏi không kể chiều thì bỏ mũi tên trong câu: `(a)-[:quen]-(b)`. Không cần ghi hai cạnh ngược nhau. Lõi đã cất mỗi cạnh ở cả hai đầu, nên đi xuôi hay đi ngược đều nhanh như nhau.

### Có trọng số hay không

Con đường 5 km và con đường 50 km đều là một cạnh. Con số gắn vào cạnh để tính toán gọi là **trọng số** (*weight*): quãng đường, số tiền, số lần gọi. Trong dự án, trọng số chỉ là một thuộc tính kiểu số của cạnh. Bạn chọn thuộc tính nào khi chạy thuật toán.

### Có tên và có thông tin

Lý thuyết chỉ có chấm và đường. Dữ liệu thật cần nhiều hơn, nên dự án dùng mô hình tên là **property graph**:

| Thêm vào | Ví dụ |
|---|---|
| **Loại** (*label*) | Đỉnh này là `người`, đỉnh kia là `công_ty` |
| **Thuộc tính** (*property*) | `tuổi: 25` trên đỉnh, `từ_năm: 2020` trên cạnh |
| **Mã** (*ID*) | Để hai người cùng tên không bị nhập làm một |

Neo4j và HugeGraph cũng dùng mô hình này. Có một mô hình khác tên là **RDF**, hay gặp trong giới nghiên cứu và dữ liệu mở. Ở đó mọi thứ, kể cả tuổi, đều là câu ba phần: `An – có tuổi – 25`. Dự án không dùng RDF.

## 2. Mười từ phải thuộc

Nhìn lại hình và đối chiếu từng dòng.

| Từ | Nghĩa | Trong hình |
|---|---|---|
| **Hàng xóm** (*neighbor*) | Đỉnh nối trực tiếp với mình | Hàng xóm của An: Dung, Bình, Chi |
| **Bậc** (*degree*) | Số cạnh chạm vào đỉnh | An có bậc 3 |
| **Bậc ra, bậc vào** | Số cạnh đi ra, số cạnh đi tới | An ra 2, vào 1 |
| **Đường đi** (*path*) | Dãy cạnh nối tiếp nhau | Dung→An→Bình→Chi |
| **Độ dài** | Số cạnh trên đường, không phải số đỉnh | Đường trên dài 3 |
| **Khoảng cách** | Độ dài của đường **ngắn nhất** | Dung tới Chi là 2, qua An |
| **Chu trình** (*cycle*) | Đường đi quay về chỗ xuất phát | Theo đúng chiều mũi tên thì không có |
| **Liên thông** (*connected*) | Từ đỉnh này đi được tới đỉnh kia | Dung với Chi có, Dung với Hà không |
| **Thành phần liên thông** | Một mảnh mà mọi đỉnh nối được với nhau | Có hai mảnh |
| **Đồ thị con** (*subgraph*) | Lấy ra vài đỉnh cùng các cạnh giữa chúng | An, Bình, Chi |

> **Hay nhầm.** "Không có chu trình" còn tùy có kể chiều hay không. Bỏ hết mũi tên thì An, Bình, Chi thành một tam giác khép kín. Đọc kết quả thuật toán nào cũng phải xem nó tính theo chiều nào.

Liên thông vì thế có hai loại:

- **Yếu** (*weakly connected*): bỏ mũi tên đi thì nối được. Thuật toán `wcc`.
- **Mạnh** (*strongly connected*): đi đúng chiều mũi tên mà tới được nhau **cả hai lượt**. Thuật toán `scc`. Nhóm tài khoản chuyển tiền vòng cho nhau chính là một mảng liên thông mạnh.

## 3. Những hình dạng có tên riêng

| Hình | Nhận ra bằng | Hay gặp ở |
|---|---|---|
| **Cây** (*tree*) | Nối liền một mảnh và không có chu trình. n đỉnh thì đúng n − 1 cạnh | Sơ đồ công ty, thư mục trên máy |
| **DAG** | Có chiều, không có chu trình | Việc nào phải làm trước việc nào; module nào gọi module nào |
| **Hai phía** (*bipartite*) | Đỉnh chia hai nhóm, cạnh chỉ nối nhóm này sang nhóm kia | Khách hàng và món hàng |
| **Ngôi sao** | Một đỉnh giữa, mọi đỉnh khác nối vào nó | Tổng đài và khách gọi tới |
| **Vòng** | Đường đi khép kín | Tiền đi lòng vòng |
| **Đầy đủ** (*clique*) | Ai cũng nối với ai | Một gia đình, một nhóm bạn thân |

Biết hình dạng là biết chọn thuật toán. Gợi ý món hàng cho khách thì cần đồ thị hai phía (`personalrank`). Tìm người giữ mạng khỏi đứt đôi thì tìm **đỉnh khớp** (`articulation_points`).

Các module của dự án là một DAG: mũi tên chỉ đi xuống. Nhờ vậy lúc nào cũng xếp được thứ tự "đọc cái nào trước". Có một vòng là không còn cái nào đọc trước được nữa.

## 4. Hình dáng của mạng lưới thật

Mạng ngoài đời không đều như lưới đánh cá. Có ba điều gần như luôn đúng, và mỗi điều ảnh hưởng tới cách viết phần mềm.

**Rất thưa.** Một triệu người thì có khoảng một nghìn tỷ cặp, nhưng mỗi người chỉ quen vài trăm người. **Mật độ** (*density*) là số cạnh thật chia cho số cạnh có thể có, và thường rất gần 0. Vì vậy không ai cất đồ thị bằng bảng ô vuông.

**Có vài đỉnh khổng lồ.** Phần lớn người có vài chục mối quan hệ, vài người có hàng triệu. Người ta gọi là phân bố lệch (*power law*), và gọi đỉnh khổng lồ là **siêu đỉnh** (*supernode*). Hỏi "bạn của bạn" mà đi ngang một siêu đỉnh thì từ mười đỉnh nhảy lên mười triệu.

Dự án phòng siêu đỉnh ở nhiều chỗ:

| Chỗ | Cách |
|---|---|
| Truy vấn | Có trần số lần đọc, chạm trần thì dừng |
| Bộ lập kế hoạch | Ước lượng số cạnh, chọn đi từ phía ít hơn |
| Thuật toán | `max_degree`: mỗi đỉnh chỉ đọc chừng này cạnh. `skip_degree`: gặp đỉnh quá đông thì không đi tiếp |
| Vẽ hình | Mỗi loại quan hệ lấy một ít kèm tổng số, không đổ hết ra |
| Xóa | Đỉnh trên 1.000 cạnh thì xóa cạnh theo từng đợt |

**Mọi người gần nhau hơn ta tưởng.** Hai người bất kỳ thường chỉ cách nhau vài bước. Hệ quả thực tế: hỏi "trong vòng 6 bước" gần như là hỏi **cả đồ thị**. Hai, ba bước là vừa.

## 5. Máy tính cất đồ thị thế nào

Lấy bốn đỉnh Dung, An, Bình, Chi và bốn cạnh.

**Danh sách cạnh.** Dễ viết, nhưng muốn biết hàng xóm của An thì phải đọc hết.

```text
(Dung, An) (An, Bình) (An, Chi) (Bình, Chi)
```

**Ma trận kề.** Hỏi "An có quen Chi không" trả lời ngay, nhưng tốn n × n ô, hầu hết là 0.

```text
        Dung  An  Bình  Chi
Dung     0    1    0     0
An       0    0    1     1
Bình     0    0    0     1
Chi      0    0    0     0
```

**Danh sách kề.** Mỗi đỉnh giữ danh sách hàng xóm của mình. Vừa gọn vừa hỏi hàng xóm nhanh. Đây là cách phổ biến nhất.

```text
Dung → An
An   → Bình, Chi
Bình → Chi
Chi  →
```

| | Có cạnh A→B không? | Mọi hàng xóm của A | Tốn chỗ |
|---|---|---|---|
| Danh sách cạnh | Đọc hết | Đọc hết | Ít |
| Ma trận kề | Tức thì | Đọc cả hàng | n² |
| Danh sách kề | Đọc hàng xóm của A | Đúng bằng số hàng xóm | Ít |

Dự án dùng **danh sách kề ở cả hai nơi**, chỉ khác hình thức:

- **Trên đĩa**, danh sách kề là những dòng RocksDB có khóa bắt đầu bằng cùng một đỉnh, nên nằm liền nhau. Xem [Trang 5, mục 4](05-luu-tru.md#4-một-cạnh-thành-những-dòng-nào).
- **Trong bộ nhớ**, khi chạy thuật toán, danh sách kề được ép thành hai mảng số liền mạch, tên là CSR. Xem [Trang 6, mục 2](06-thuat-toan.md#2-cất-đồ-thị-trong-bộ-nhớ-csr).

Tính chất "hỏi hàng xóm mà không phải tra chỉ mục toàn cục" có tên trong giới đồ thị: **index-free adjacency**. Ở đây nói cho đúng thì vẫn có một lần tìm khóa trong RocksDB, sau đó đọc liền một mạch.

### Tự gõ thử

```java
// Tự gõ: DoThiNho.java
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DoThiNho {
    final Map<String, List<String>> di = new LinkedHashMap<>();
    final Map<String, List<String>> den = new LinkedHashMap<>();
    int soCanh;

    void noi(String tu, String toi) {
        for (String nguoi : List.of(tu, toi)) {
            di.putIfAbsent(nguoi, new ArrayList<>());
            den.putIfAbsent(nguoi, new ArrayList<>());
        }
        di.get(tu).add(toi);
        den.get(toi).add(tu);
        soCanh++;
    }

    List<Set<String>> manh() {
        List<Set<String>> ketQua = new ArrayList<>();
        Set<String> daThay = new LinkedHashSet<>();
        for (String batDau : di.keySet()) {
            if (!daThay.add(batDau)) continue;
            Set<String> mot = new LinkedHashSet<>(List.of(batDau));
            var cho = new ArrayDeque<>(mot);
            while (!cho.isEmpty()) {
                String nguoi = cho.poll();
                List<String> ke = new ArrayList<>(di.get(nguoi));
                ke.addAll(den.get(nguoi));
                for (String nguoiKe : ke) if (daThay.add(nguoiKe)) {
                    mot.add(nguoiKe);
                    cho.add(nguoiKe);
                }
            }
            ketQua.add(mot);
        }
        return ketQua;
    }

    public static void main(String[] args) {
        var g = new DoThiNho();
        g.noi("Dung", "An");
        g.noi("An", "Bình");
        g.noi("Bình", "Chi");
        g.noi("An", "Chi");
        g.noi("Hà", "Khoa");
        for (String nguoi : g.di.keySet()) {
            System.out.println(nguoi + ": bậc ra " + g.di.get(nguoi).size() + ", bậc vào " + g.den.get(nguoi).size());
        }
        int n = g.di.size();
        System.out.println(n + " đỉnh, " + g.soCanh + " cạnh");
        System.out.printf("Mật độ %.3f%n", (double) g.soCanh / (n * (n - 1)));
        System.out.println("Các mảnh rời: " + g.manh());
    }
}
```

In ra:

```text
Dung: bậc ra 1, bậc vào 0
An: bậc ra 2, bậc vào 1
Bình: bậc ra 1, bậc vào 1
Chi: bậc ra 0, bậc vào 2
Hà: bậc ra 1, bậc vào 0
Khoa: bậc ra 0, bậc vào 1
6 đỉnh, 5 cạnh
Mật độ 0.167
Các mảnh rời: [[Dung, An, Bình, Chi], [Hà, Khoa]]
```

Cộng cột "bậc ra" được 5, cộng cột "bậc vào" cũng được 5, đúng bằng số cạnh. Lúc nào cũng vậy, vì mỗi cạnh có một đầu ra và một đầu vào. Khi kiểm thử một thuật toán, những điều **luôn đúng** như thế quý hơn nhiều so với một đáp án chép sẵn.

## 6. Bảng hay đồ thị?

Câu hỏi: *trong vòng ba bước từ An có những ai?*

Với bảng `quen(tu, toi)`, phải viết câu đệ quy:

```sql
with recursive di(nguoi, buoc) as (
    select toi, 1 from quen where tu = 'An'
    union
    select q.toi, d.buoc + 1 from di d join quen q on q.tu = d.nguoi where d.buoc < 3
)
select distinct nguoi from di;
```

Với đồ thị:

```text
MATCH (:người {tên: 'An'})-[:quen*1..3]->(b) RETURN DISTINCT b.tên
```

Khác biệt không chỉ ở độ dài. Trong bảng, mỗi bước là một lần **tra chỉ mục của cả bảng** `quen`. Trong đồ thị, mỗi bước là đọc tiếp ở đúng chỗ của đỉnh đó.

Nhưng đừng vội kết luận đồ thị hơn. Mỗi thứ giỏi một kiểu:

| Câu hỏi | Hợp với |
|---|---|
| Tổng doanh thu theo tháng, theo tỉnh | Bảng |
| Danh sách đơn hàng, có phân trang, có lọc | Bảng |
| An nối với Bình qua những ai | Đồ thị |
| Nhóm tài khoản nào hay chuyển vòng cho nhau | Đồ thị |
| Nếu máy này hỏng thì những dịch vụ nào hỏng theo | Đồ thị |
| Ghi nhật ký hàng tỷ dòng, chỉ thêm, không nối | Không cái nào, dùng kho nhật ký |

**Ba dấu hiệu nên dùng đồ thị:** câu hỏi có chữ "nối với", "qua", "trong vòng mấy bước"; số bước không biết trước; hoặc bạn đang viết câu SQL nối cùng một bảng với chính nó ba lần trở lên.

**Dấu hiệu không nên:** câu hỏi nào cũng là lọc và cộng trên một bảng. Lúc đó dùng PostgreSQL cho đỡ mệt. Chính dự án này cũng cất tài khoản, vai trò, lịch sử trong bảng SQL chứ không cất vào đồ thị của mình.

## 7. Vẽ dữ liệu thành đồ thị

Đây là kỹ năng dùng nhiều nhất, và không có đáp án duy nhất. Có năm quy tắc giúp đỡ sai.

### Quy tắc 1: danh từ thành đỉnh, động từ thành cạnh

Viết câu hỏi bạn muốn hỏi ra giấy trước. *"**Khách** nào đã **mua** **món hàng** mà người **quen** của họ cũng **mua**?"* Gạch chân: đỉnh là khách, món hàng; cạnh là mua, quen.

Làm ngược lại, vẽ trước rồi mới nghĩ câu hỏi, thì hay ra một hình đẹp mà không trả lời được gì.

### Quy tắc 2: thuộc tính hay đỉnh?

Tỉnh của An là "Hà Nội". Để nó làm thuộc tính hay tạo hẳn một đỉnh Hà Nội?

| Nên là thuộc tính khi | Nên là đỉnh khi |
|---|---|
| Chỉ để xem, để lọc | Muốn hỏi "ai cùng ở đây với An" |
| Không có thông tin gì riêng | Có thông tin riêng: dân số, vùng miền |
| Mỗi người một khác: số tiền, ngày sinh | Nhiều người dùng chung |

Cẩn thận với đỉnh kiểu "Giới tính Nam": một nửa đồ thị nối vào nó, thành siêu đỉnh mà chẳng trả lời được câu nào hay hơn thuộc tính.

### Quy tắc 3: sự kiện có nhiều bên thì thành đỉnh

"An bán nhà cho Bình, có Chi làm chứng, ngày 5 tháng 3." Một cạnh chỉ nối được **hai** đầu. Ở đây có ba người. Biến sự kiện thành một đỉnh:

```text
An ──bán──> (Hợp đồng 05/03) <──mua── Bình
                   ▲
                   └──làm chứng── Chi
```

### Quy tắc 4: nối nhiều lần thì phải phân biệt được các lần

An chuyển tiền cho Bình mười lần. Có hai cách, tùy câu hỏi:

- Cần biết từng lần: cho phép nhiều cạnh, mỗi cạnh có một **khóa sắp xếp** (*sort key*) như thời điểm. Trong phần khai báo loại cạnh, đó là ô "cho nối nhiều lần".
- Chỉ cần tổng: một cạnh duy nhất với `tổng_tiền`, `số_lần`, để thuộc tính **cộng dồn** khi ghi.

### Quy tắc 5: chọn mã cho đỉnh ngay từ đầu

Mã sai thì một người thành hai đỉnh, hoặc hai người thành một. Sửa sau rất đau.

| Cách | Khi nào | Tên trong schema |
|---|---|---|
| Lấy từ khóa chính | Dữ liệu có mã sẵn: mã nhân viên, số tài khoản | `PRIMARY_KEY` |
| Người dùng tự đặt | Mã do hệ thống khác cấp | `CUSTOMIZE_STRING`, `CUSTOMIZE_NUMBER`, `CUSTOMIZE_UUID` |
| Máy tự sinh | Không có gì để phân biệt | `AUTOMATIC` |

**Đừng dùng tên người làm khóa chính** với dữ liệu thật. Ví dụ "An quen Bình" trong tài liệu làm vậy chỉ để dễ đọc.

### Ví dụ trọn vẹn: từ bốn bảng ra một đồ thị

```text
nguoi(ma, ten, sinh)                          → đỉnh  người       khóa: ma
tai_khoan(so, ma_chu, so_du)                  → đỉnh  tài_khoản   khóa: so
                                              → cạnh  sở_hữu      người → tài_khoản   (từ cột ma_chu)
chuyen_tien(tu_so, den_so, luc, so_tien)      → cạnh  chuyển      tài_khoản → tài_khoản   khóa sắp xếp: luc
lam_viec(ma_nguoi, ma_cong_ty, tu_nam)        → cạnh  làm_ở       người → công_ty
```

Nhìn ra quy luật: bảng có khóa riêng thành **đỉnh**, cột khóa ngoại thành **cạnh**, bảng chỉ để nối hai bảng thành **cạnh có thuộc tính**. Phần "Dựng từ cơ sở dữ liệu" của dự án làm đúng như vậy, xem [`GraphPlanner`](../ma-nguon/ingest/tu-bang.md#graphplannerjava) và [Trang 9](09-du-lieu.md#4-bảng-quan-hệ-thành-đồ-thị).

## 8. Schema: khai báo trước hay để tự do

| | Khai báo trước | Tự do |
|---|---|---|
| Ví dụ | HugeGraph, dự án này | Neo4j khi chưa đặt ràng buộc |
| Gõ nhầm `tuoii` | Báo lỗi ngay | Âm thầm tạo thuộc tính mới |
| Bắt đầu | Phải khai báo đã | Ghi được ngay |
| Thiếu trường bắt buộc | Bị từ chối | Vẫn ghi được |

Dự án chọn khai báo trước. Để đỡ mệt, khi nhập từ file hay từ cơ sở dữ liệu, máy tự đề xuất cấu trúc và bạn chỉ việc sửa.

**Chỉ mục** là một phần của schema. Đồ thị giúp đi từ An sang hàng xóm, nhưng **tìm ra An** lúc đầu thì vẫn cần chỉ mục, y như SQL. Năm kiểu:

| Kiểu | Trả lời được |
|---|---|
| `SECONDARY` | Tỉnh **bằng** "Hà Nội" |
| `RANGE` | Tuổi **từ** 20 **đến** 30 |
| `SEARCH` | Tên **có từ** "nguyen", không cần dấu |
| `SHARD` | Tỉnh bằng "Hà Nội" **và** tuổi trên 30 |
| `UNIQUE` | Không có hai người cùng số căn cước |

## 9. Hỏi đồ thị: hai ngôn ngữ, ba kiểu câu hỏi

Cùng một câu, hai cách viết:

```text
Cypher     MATCH (a:người {tên: 'An'})-[:quen]->(b) RETURN b.tên
Gremlin    g.V().has('người', 'tên', 'An').out('quen').values('tên')
```

Cypher **vẽ ra hình cần tìm**, máy tự nghĩ cách tìm. Kiểu này gọi là *khai báo* (*declarative*), như SQL. Gremlin **kể từng bước đi**, gọi là *mệnh lệnh* (*imperative*). Người mới nên bắt đầu với Cypher.

Mọi câu hỏi về đồ thị rơi vào ba nhóm:

| Nhóm | Ví dụ | Dùng |
|---|---|---|
| **Tìm mẫu** | Ai quen An và cùng công ty với Bình? | Câu truy vấn |
| **Tìm đường** | An nối với Chi thế nào? Đường nào rẻ nhất? | `shortestPath` trong Cypher, hoặc thuật toán đi từ vài đỉnh |
| **Nhìn toàn cảnh** | Ai quan trọng nhất? Có những nhóm nào? | Thuật toán trên cả đồ thị |

## 10. Từ vựng về "quan trọng" và "nhóm"

Hai từ mà mỗi thuật toán hiểu một cách. Chọn sai thước đo thì ra kết quả đúng mà vô nghĩa.

| "Quan trọng" theo nghĩa | Thuật toán | Ví dụ |
|---|---|---|
| Quen nhiều người | `degree` | Người bán hàng |
| Được người quan trọng nhắc tới | `pagerank`, `eigenvector_centrality` | Chuyên gia đầu ngành |
| Quan trọng **với riêng An** | `ppr` (PageRank cá nhân) | Gợi ý bạn bè cho An |
| Gần mọi người | `closeness_centrality` | Chỗ đặt kho hàng |
| Đứng giữa các đường đi | `betweenness_centrality` | Người trung gian |
| Biết chỉ chỗ, hoặc là chỗ đáng đến | `hits` | Trang tổng hợp, và trang được tổng hợp |

| "Nhóm" theo nghĩa | Thuật toán |
|---|---|
| Nối được với nhau, dù xa | `wcc` |
| Đi vòng được về nhau theo đúng chiều | `scc` |
| Bên trong dày, ra ngoài thưa | `leiden`, `louvain` |
| Ai cũng có ít nhất k bạn trong nhóm | `kcore` |
| Một người thuộc nhiều nhóm | `slpa` |

Cách từng thuật toán làm việc ở [Trang 6](06-thuat-toan.md).

## 11. Bài tập

1. **Vẽ tay.** Lấy gia đình bạn, vẽ đỉnh và cạnh với hai loại cạnh `là_cha_mẹ_của` và `kết_hôn`. Vì sao không cần loại cạnh `là_con_của`?
2. **Tính tay.** Trong hình đầu trang, thêm cạnh Chi→Dung. Có thêm chu trình nào? Mảng liên thông mạnh gồm những ai?
3. **Mô hình hóa.** Một thư viện có sách, tác giả, người mượn, lượt mượn (ngày mượn, ngày trả). Vẽ đồ thị trả lời được: "người mượn cuốn này còn hay mượn cuốn nào?"
4. **Tìm chỗ dở.** Đồng nghiệp tạo loại đỉnh `ngày` với 365 đỉnh, mọi giao dịch nối vào ngày của nó. Có gì không ổn?
5. **Viết mã.** Thêm vào `DoThiNho` hàm `khoangCach(a, b)`. Gợi ý: hàng đợi `cho` đã có sẵn, chỉ cần nhớ thêm mỗi người cách `a` mấy bước.

**Gợi ý lời giải.**

- Bài 1: đi ngược cạnh `là_cha_mẹ_của` là ra con. Ghi cả hai thì phải nhớ sửa cả hai.
- Bài 2: có hai chu trình, Dung→An→Chi→Dung và Dung→An→Bình→Chi→Dung. Mảng liên thông mạnh gồm cả bốn người.
- Bài 3: `người ──mượn {ngày mượn, ngày trả}──> sách <──viết── tác giả`. Mượn lại lần hai được nên cạnh `mượn` cần khóa sắp xếp là ngày mượn. Câu hỏi: đi ngược từ sách ra người, rồi đi xuôi ra sách khác, đếm.
- Bài 4: mỗi ngày thành một siêu đỉnh. Câu "giao dịch từ ngày A tới ngày B" dùng thuộc tính có chỉ mục `RANGE` thì nhanh và gọn hơn.

## 12. Nhớ lại nhanh

- Đồ thị là đỉnh và cạnh. *Property graph* thêm loại, thuộc tính, mã.
- Bậc là số cạnh, khoảng cách là số cạnh của đường ngắn nhất.
- Liên thông yếu bỏ qua chiều, liên thông mạnh thì không.
- Mạng thật thưa, có siêu đỉnh, và chỉ cần vài bước là tới gần như mọi người.
- Danh sách kề là cách cất phổ biến nhất, trên đĩa lẫn trong bộ nhớ.
- Danh từ thành đỉnh, động từ thành cạnh, sự kiện nhiều bên thành đỉnh.
- Đồ thị giỏi câu hỏi về đường đi và quan hệ. Cộng và lọc thì bảng giỏi hơn.

Tiếp theo: [Trang 14. Công cụ làm việc](14-cong-cu.md).

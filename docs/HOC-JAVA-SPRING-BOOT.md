# Học Java, Spring Framework và Spring Boot qua Graph Platform

> **Đọc cùng phiên bản hiện tại.** Bài học giữ một số tên lớp và ví dụ của kiến trúc cũ. Các liên kết dẫn tới mã hiện hành hoặc phần xử lý tương ứng khi lớp đã đổi tên. Ký hiệu “bản cũ” giữ đường dẫn để tra cứu lịch sử. Để theo đúng mã đang chạy, mở [bản đồ mã nguồn](README.md) và [hướng dẫn theo từng lớp](../graph-ui/public/huong-dan/ma-nguon/ban-do.md).

**Bắt đầu bằng một câu hỏi nhỏ.** Nếu Dung quen An, An quen Bình và Bình quen Chi, Dung cần nhờ chuyển lời mấy lần để đến Chi? [Làm bài 1 ngay](#danh-gia). Bạn chỉ cần giấy và bút cho bài này.

Sách có hai phần trong cùng một file. **Phần A** có 31 bài học theo thứ tự. Mỗi bài giải quyết một vấn đề trong sáu bước cố định. **Phần B** có các chương cùng số để tra cứu sâu, gồm mã chạy được, bài debug, cấu trúc kho và phân tích thuật toán. Ở lượt đầu, bạn có thể đọc liên tục phần A. Chỉ mở chương sâu khi muốn thực hành hoặc tìm hiểu cơ chế bên dưới.

| Bước trong mọi bài | Việc của bạn |
|---|---|
| 1. Bài toán | Đọc câu hỏi và đoán đáp án. |
| 2. Khái niệm cần biết | Hiểu từ mới trước khi gặp nó trong code. |
| 3. Ví dụ đầu vào | Ghi lại đúng dữ liệu, chú ý khi bài thay đổi một cạnh hoặc một điều kiện. |
| 4. Theo dõi từng bước | Che kết quả, tự tính trên giấy rồi so từng giá trị. |
| 5. Đối chiếu mã nguồn | Mở đúng file, tìm phương thức và biến đã giải thích. |
| 6. Tự làm và kiểm tra | Thay một điều kiện, tự trả lời rồi xem lời giải. |

**Buổi đầu tiên.** Làm bài 1, chạy `Chao.java` ở bài 2 và tự gõ `DemCanh.java` ở bài 3. Nếu giải thích được vì sao An có 2 cạnh vào và từ Dung đến Chi cần 3 lần chuyển, bạn đã có thể chuyển sang học đối tượng ở bài 4.

**Nếu bạn đang đọc code dự án**, có thể bắt đầu từ một tình huống sau.

- [Bài 7–10](#spring) đi từ cách Spring tạo `TasksApi` tới câu SQL và hai trang JSON. [Xem bảng task trong V1](#sql-task) · [Chạy DocTrangTest](#lab-trang).
- [Bài 11–12](#security) theo `Reach`, `RightsCompiler` và `AuthObjects` để tính quyền rồi lưu thay đổi. [Chạy PhamViTest](#lab-quyen).
- [Bài 13](#du-lieu) giải thích vì sao một file hai người chỉ tạo được một đỉnh. [Xem năm file nhập và xuất](#sau-13).
- [Bài 15–19](#store) từ một cạnh đến khóa byte, chỉ mục và rollback. [Chạy HanhTrinhTest](#sau-19).
- [Bài 22–26](#da-luong) dựng mảng, tìm đường, tính PageRank và chia nhóm. [Tra 53 mục đăng ký](#sau-26).
- [Bài 28](#ai) tính điểm tìm tài liệu. [Theo các file schema.txt, plan.txt, query.txt và mcp.txt](#tep-ai).
- [Lịch học 16 tuần và 8 tuần](#ke-hoach-hoc) · [Đề tự kiểm có đáp án](#tu-kiem) · [Đồ án](#do-an) · [Thuật ngữ](#thuat-ngu).

**Khi đọc trong VS Code**, dùng Ctrl+Shift+V để xem bản trình bày. Các liên kết tên lớp mở mã nguồn trong cùng repo. Nếu code đã thay đổi, tìm theo tên phương thức. Đặt điểm dừng bằng cách bấm vào lề trái cạnh số dòng. Dùng Debug Test để chạy đến điểm dừng, F10 chạy qua dòng, F11 đi vào phương thức. Lệnh Maven chạy ở `graph-platform/graph-server`. Bài Java thuần dùng thư mục trống riêng. Các lớp test mới chỉ nằm trong sách, có hướng dẫn tạo file trên bản sao học tập.

<a id="muc-luc"></a>

## Mục lục

**Java từ chương trình đầu tiên tới nhiều luồng**

- [01. Đọc bốn mũi tên để tìm đường từ Dung đến Chi](#danh-gia) · [Đọc sâu](#sau-01)
- [02. Chạy được một file Java và biết máy đang chạy file nào](#jdk) · [Đọc sâu](#sau-02)
- [03. Đếm cạnh đi vào An bằng biến, vòng lặp và điều kiện](#java) · [Đọc sâu](#sau-03)
- [04. Gói hai đầu cạnh vào một đối tượng và gọi phương thức](#oop) · [Đọc sâu](#sau-04)
- [05. Chọn List, Set hay Map để lưu hàng xóm](#collections) · [Đọc sâu](#sau-05)
- [06. Hai luồng cùng tăng một số, vì sao mất một lần tăng?](#dong-thoi) · [Đọc sâu](#sau-06)

**Spring Framework, Spring Boot, HTTP và SQL**

- [07. Spring tạo đối tượng và đưa nó vào constructor bằng cách nào?](#spring) · [Đọc sâu](#sau-07)
- [08. Từ main của Spring Boot tới lúc có thể nhận yêu cầu](#boot) · [Đọc sâu](#sau-08)
- [09. Theo một yêu cầu HTTP vào đúng phương thức TasksApi.list](#mvc) · [Đọc sâu](#sau-09)
- [10. Tại sao muốn lấy hai tác vụ, SQL lại đọc ba dòng?](#jdbc) · [Đọc sâu](#sau-10)
- [11. Đọc Reach.java để tính một người thật sự được sửa nhãn nào](#security) · [Đọc sâu](#sau-11)
- [12. Theo một thay đổi quyền từ lúc bắt đầu đến khi chốt SQL](#buoi-dau) · [Đọc sâu](#sau-12)
- [13. Một file CSV có hai người, tại sao chỉ nhập được một?](#du-lieu) · [Đọc sâu](#sau-13)

**Mô hình dữ liệu và cách xây kho đồ thị**

- [14. Tạo kiểu người khác gì với tạo một người tên An?](#schema) · [Đọc sâu](#sau-14)
- [15. Một cạnh được ghi ở đâu để đọc nhanh từ cả hai phía?](#store) · [Đọc sâu](#sau-15)
- [16. Đọc khóa 08 41 6e 00 và tìm mọi cạnh đi từ An](#byte) · [Đọc sâu](#sau-16)
- [17. Sửa tuổi An từ 20 lên 21, cần thay đổi những khóa nào?](#chi-muc) · [Đọc sâu](#sau-17)
- [18. Một người vừa ghi tuổi 21, vì sao người khác vẫn đọc 20?](#giao-dich-kho) · [Đọc sâu](#sau-18)
- [19. Đặt lỗi đúng chỗ để kiểm tra rollback bằng Java](#thuc-hanh) · [Đọc sâu](#sau-19)

**Truy vấn, tác vụ và thuật toán**

- [20. Hai câu truy vấn khác nhau cùng đếm bốn cạnh như thế nào?](#truy-van) · [Đọc sâu](#sau-20)
- [21. Điều gì xảy ra giữa lúc nhận mã tác vụ và lúc có kết quả?](#tac-vu) · [Đọc sâu](#sau-21)
- [22. Biến danh sách hàng xóm thành hai mảng số trong RAM](#da-luong) · [Đọc sâu](#sau-22)
- [23. Tự tìm đường bằng BFS và giải thích vì sao đường đó ngắn nhất](#duong-di) · [Đọc sâu](#sau-23)
- [24. Tự tính vì sao An nhận 0,404 điểm PageRank ở vòng đầu](#pagerank) · [Đọc sâu](#sau-24)
- [25. Tại sao cùng một đồ thị lại có hai hoặc ba nhóm liên thông?](#cong-dong) · [Đọc sâu](#sau-25)
- [26. Chọn thuật toán từ câu hỏi thay vì học thuộc 53 tên](#danh-muc) · [Đọc sâu](#sau-26)

**Kết nối, kiểm thử và đồ án**

- [27. Kafka đã đọc bản tin 42, khởi động lại nên đọc từ đâu?](#tich-hop) · [Đọc sâu](#sau-27)
- [28. Từ câu hỏi tiếng Việt đến đoạn tài liệu dùng để trả lời](#ai) · [Đọc sâu](#sau-28)
- [29. Viết test phát hiện một lỗi mà phép đếm vẫn cho qua](#kiem-thu) · [Đọc sâu](#sau-29)
- [30. Phân biệt Java, Spring Framework, Spring Boot và thư viện kết nối](#he-sinh-thai) · [Đọc sâu](#sau-30)
- [31. Tự thiết kế phép đếm hàng xóm phân biệt và bảo vệ kết quả](#lo-trinh) · [Đọc sâu](#sau-31)

---

## Phần A · Học theo từng bài

<a id="danh-gia"></a>

## Bài 01 · Đọc bốn mũi tên để tìm đường từ Dung đến Chi

### 1. Bài toán

Có năm người. Dung muốn nhờ người quen chuyển lời cho Chi. Nếu mỗi lần chỉ được đi theo một mũi tên, cần chuyển mấy lần? Lấy giấy vẽ lại hình trước khi mở Java.

### 2. Khái niệm cần biết

**Đỉnh** là một đối tượng được lưu riêng, ở đây là một người. **Cạnh** là quan hệ giữa hai đỉnh. Quy ước An → Bình nghĩa là An có thể chuyển lời trực tiếp cho Bình. Chưa có dữ kiện cho chiều ngược lại.

**Đường đi** là chuỗi cạnh nối tiếp nhau. Độ dài trong bài này bằng số lần chuyển lời. Một người có thể có mặt trong danh sách mà không có quan hệ nào.

### 3. Ví dụ đầu vào

```text
Dung ───→ An ───→ Bình       Em
          ↑         │
          └── Chi ←─┘
```

Đọc mũi tên phía dưới từ phải sang trái. Nó đi từ Chi về An. Hãy đặt ngón tay ở Dung và thử đi đến Chi.

### 4. Theo dõi từng bước

| Lượt | Đang ở | Được đi tới | Chuỗi đã đi |
|---:|---|---|---|
| 0 | Dung | An | Dung |
| 1 | An | Bình | Dung → An |
| 2 | Bình | Chi | Dung → An → Bình |
| 3 | Chi | Đã đến đích | Dung → An → Bình → Chi |

Có **bốn người trên đường, ba lần chuyển**. Vì ở mỗi điểm trước Chi chỉ có một lựa chọn, không có ngả nào ngắn hơn. Nếu tiếp tục từ Chi, bạn sẽ trở lại An. Khi viết chương trình, cần nhớ ai đã gặp để tránh lặp mãi.

### 5. Đối chiếu mã nguồn

Mở [`AlgorithmApiTest.create`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L63). Tìm danh sách năm tên rồi tìm bốn cặp tên. Cặp `"Dung-An"` được tách theo dấu gạch, tên bên trái được truyền vào trước. Sang [`local`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L169), chỉ đọc `source`, `target`, `direction` và hai dòng kiểm tra kết quả. `OUT` yêu cầu đi theo chiều mũi tên.

Nếu bạn đếm được bốn người trong dữ liệu gốc, hãy tìm Em trong danh sách tên. Từ danh sách cạnh riêng lẻ, ta không thể suy ra Em tồn tại.

### 6. Tự làm và kiểm tra

Giữ nguyên hình. Có đi được từ Chi về Dung không? Nếu được đi ngược chiều mọi mũi tên **lẫn** đi xuôi, từ Dung sang Chi ngắn nhất bao nhiêu bước?

**Lời giải**

Theo hướng gốc, Chi → An → Bình → Chi chỉ quay lại chỗ cũ. Không có cạnh nào trỏ vào Dung. Khi được đi cả hai chiều, Dung → An → Chi mất hai bước vì có thể đi ngược cạnh Chi → An. Không thể đi trong một bước vì không có cạnh trực tiếp giữa Dung và Chi.

[↑ Mục lục](#muc-luc) · [Đọc sâu 01 · Bản đồ hệ thống và cách học qua một đồ thị](#sau-01) · [Bài 02 →](#jdk)

---

<a id="jdk"></a>

## Bài 02 · Chạy được một file Java và biết máy đang chạy file nào

### 1. Bài toán

Bạn gõ chữ `Dung` vào mã nguồn. Vì sao sửa thành `An`, chạy lại mà đôi khi màn hình vẫn in `Dung`? Hãy tự tạo hiện tượng đó trong thư mục học riêng.

### 2. Khái niệm cần biết

File `.java` chứa văn bản bạn viết. Trình biên dịch `javac` kiểm tra cú pháp và tạo file `.class` chứa các lệnh gọi là **bytecode**. Máy ảo Java, viết tắt **JVM**, thực thi các lệnh ấy. **JDK** là bộ công cụ gồm cả trình biên dịch và môi trường để chạy chương trình.

Dự án dùng Java 25. Mở PowerShell, chạy `java -version` và `javac -version`. Cả hai cần báo phiên bản 25 cho loạt bài này. Nếu máy đang dùng JDK khác, xem [cách chọn đúng JDK trên máy này](#sau-02) rồi quay lại.

### 3. Ví dụ đầu vào

Tạo thư mục trống ngoài mã ứng dụng, mở terminal ngay tại đó. Lưu đoạn sau thành **`Chao.java`** với mã hóa UTF-8.

```java
public class Chao {
    public static void main(String[] args) {
        System.out.println("Dung");
    }
}
```

Dòng đầu đặt tên lớp. Tên sau `class` trùng tên file trước đuôi `.java`. JVM bắt đầu từ `main` của lớp này. Hai dấu ngoặc nhọn bao phần việc cần làm. `println` in giá trị trong ngoặc rồi xuống dòng. Dấu chấm phẩy kết thúc câu lệnh.

### 4. Theo dõi từng bước

| Việc bạn làm theo thứ tự | Trạng thái sau bước đó |
|---|---|
| `javac -encoding UTF-8 Chao.java` | Có thêm `Chao.class`. Chưa in tên. |
| `java -cp . Chao` | JVM tìm lớp trong thư mục hiện tại, in `Dung`. |
| Sửa chuỗi thành `"An"` rồi lưu file .java | Bản đã biên dịch vẫn chứa Dung. |
| Chỉ chạy `java -cp . Chao` | Vẫn thấy `Dung`. |
| Chạy lại cả hai lệnh đầu | Lần này in `An`. |

Dấu chấm sau `-cp` chỉ thư mục hiện tại. Trong các bài tiếp theo, dùng hai lệnh đầu và thay `Chao` bằng tên lớp tương ứng.

### 5. Đối chiếu mã nguồn

Mở [`GraphPlatformApplication`](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java#L12). Ở đó cũng có `main`, chỉ có dòng công việc bên trong khác đi. Chương trình này cần nhiều thư viện. [POM](../graph-server/pom.xml) là file Maven đọc để biết cần thư viện nào và cách xây dựng chương trình.

Mở terminal thứ hai trong `graph-platform/graph-server`. Lệnh `mvn -v` cho biết Maven đang dùng Java nào. Nếu lệnh `javac` chạy được mà Maven báo không hỗ trợ phiên bản 25, so hai đường dẫn JDK trước.

### 6. Tự làm và kiểm tra

Đã biên dịch xong Chao. Nếu chỉ sửa nội dung file nguồn mà chưa biên dịch lại, `javap -classpath . -c Chao` mô tả bản nào?

**Lời giải**

`javap` đọc bản đã biên dịch trong `Chao.class`. Xem chuỗi sau lệnh `ldc`. Thay chuỗi, biên dịch lại và so hai kết quả. Nếu dùng chế độ chạy thẳng `java Chao.java` thì Java đọc file nguồn, nên thí nghiệm ở trên cố ý chạy theo tên lớp.

[↑ Mục lục](#muc-luc) · [Đọc sâu 02 · JDK, bytecode, JVM và Maven từ dòng lệnh tới ứng dụng](#sau-02) · [Bài 03 →](#java)

---

<a id="java"></a>

## Bài 03 · Đếm cạnh đi vào An bằng biến, vòng lặp và điều kiện

### 1. Bài toán

Bảng có bốn cạnh. Muốn biết có mấy cạnh **kết thúc** ở An, bạn sẽ nhìn cột nào và tăng bộ đếm lúc nào?

### 2. Khái niệm cần biết

Mỗi biến có tên, kiểu và giá trị. `int dem = 0` tạo biến số nguyên có giá trị ban đầu 0. `String` giữ văn bản. `String[]` là mảng các chuỗi. Dấu `=` gán giá trị bên phải cho biến bên trái. Vì thế `dem = dem + 1` đọc số cũ, cộng 1 rồi ghi số mới.

Bốn cạnh theo thứ tự An → Bình, Bình → Chi, Chi → An, Dung → An. Bài này chỉ cần cột đích nên có thể dùng một mảng bốn tên.

### 3. Ví dụ đầu vào

Lưu **`DemCanh.java`** và chạy như bài 2.

```java
public class DemCanh {
    public static void main(String[] args) {
        String[] dich = {"Bình", "Chi", "An", "An"};
        int dem = 0;
        for (String ten : dich) {
            if (ten.equals("An")) {
                dem = dem + 1;
            }
        }
        System.out.println(dem);
    }
}
```

Đọc `for (String ten : dich)` thành “với mỗi tên trong mảng đích”. Mỗi lượt, biến `ten` nhận một phần tử. `equals` so nội dung hai chuỗi, cho giá trị đúng hoặc sai. `if` chỉ chạy khối trong ngoặc nhọn khi điều kiện đúng.

### 4. Theo dõi từng bước

| Lượt | `ten` | `ten.equals("An")` | `dem` trước → sau |
|---:|---|---|---|
| 1 | Bình | false | 0 → 0 |
| 2 | Chi | false | 0 → 0 |
| 3 | An | true | 0 → 1 |
| 4 | An | true | 1 → 2 |

Lệnh in nằm ngoài vòng lặp nên chỉ thấy **2** một lần. Đặt con trỏ ở dấu đóng ngoặc của `for` để IDE đánh dấu đúng khối. Mỗi cặp ngoặc nhọn quyết định một lệnh được chạy bao nhiêu lần.

### 5. Đối chiếu mã nguồn

Đối chiếu [vòng lặp tạo bốn cạnh](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java). Mỗi phần tử tại đó là cả cặp như `"Chi-An"`. `pair.split("-")[1]` lấy phần thứ hai vì Java đánh chỉ số từ 0. Muốn lấy nguồn hãy dùng chỉ số 0.

Trong hình, có hai nguồn khác nhau cùng trỏ đến An. Nếu xóa tên đích trùng nhau trước khi đếm thì kết quả sẽ sai.

### 6. Tự làm và kiểm tra

Đặt `System.out.println(dem)` ngay sau dấu đóng của `if` nhưng vẫn ở trong `for` và bỏ lệnh in cũ. Bốn dòng in ra sẽ là gì? Đổi tiếp điều kiện thành `ten.equals("Em")`.

**Lời giải**

Lần đầu in 0, 0, 1, 2 trên bốn dòng, ứng với cột cuối trong bảng. Lần sau in bốn số 0. Em có trong danh sách đỉnh nhưng không xuất hiện ở cột đích. Nếu lần đầu chỉ in 1 và 2, bạn đã đặt lệnh in bên trong `if`.

[↑ Mục lục](#muc-luc) · [Đọc sâu 03 · Java từ đầu bằng chương trình quản lý năm người](#sau-03) · [Bài 04 →](#oop)

---

<a id="oop"></a>

## Bài 04 · Gói hai đầu cạnh vào một đối tượng và gọi phương thức

### 1. Bài toán

Bài 3 giữ được đích nhưng làm mất nguồn. Bây giờ ta muốn hỏi cả “cạnh nào tới An?” lẫn “cạnh đó từ ai?”. Làm sao giữ hai tên luôn đi cùng nhau?

### 2. Khái niệm cần biết

**Kiểu** mô tả hình dạng dữ liệu. **Đối tượng** là một giá trị cụ thể được tạo theo kiểu ấy. `record Canh(String tu, String den)` định nghĩa một kiểu bản ghi có hai thành phần. Mỗi lần gọi `new Canh(...)`, ta tạo một cạnh bằng hai đối số theo đúng thứ tự.

**Phương thức** đặt tên cho một công việc. Trong `boolean toi(String ai)`, `toi` là tên, `ai` là dữ liệu nhận vào, `boolean` cho biết phương thức trả về đúng hoặc sai. `return` gửi kết quả về nơi gọi.

### 3. Ví dụ đầu vào

Lưu **`DocCanh.java`**. Đoạn này thay cặp chữ ngăn bằng dấu gạch bằng một đối tượng có tên trường rõ ràng.

```java
public class DocCanh {
    record Canh(String tu, String den) {
        boolean toi(String ai) {
            return den.equals(ai);
        }
    }

    public static void main(String[] args) {
        Canh e = new Canh("Dung", "An");
        if (e.toi("An")) {
            System.out.println(e.tu());
        }
    }
}
```

### 4. Theo dõi từng bước

1. `new Canh("Dung", "An")` tạo đối tượng có `tu = "Dung"` và `den = "An"`. Biến `e` cho phép ta truy cập đối tượng đó.
2. `e.toi("An")` chuyển vào phương thức của chính cạnh e. Lúc này `ai` nhận `"An"`.
3. Trong thân phương thức, `den.equals(ai)` là `"An".equals("An")`. Kết quả true quay lại vị trí của lời gọi trong `if`.
4. `e.tu()` là phương thức đọc thành phần do Java tạo cho record. Màn hình in **Dung**. Ta lọc theo đích, sau đó in nguồn.

### 5. Đối chiếu mã nguồn

Mở [record Task](../graph-server/src/main/java/vn/graphplatform/task/model/Task.java) của dự án. Tìm hai thành phần `status` và `progress`. Với một biến `task` kiểu Task, cách đọc là `task.status()` và `task.progress()`. Mở tiếp `brief` (bản cũ, `compat/task/TasksApi.java#L134`) để thấy đúng hai lời gọi đó.

`Task.Status` là enum, tức kiểu chỉ nhận một trong các giá trị được khai báo. `finished()` là phương thức tác giả tự viết. So nó với `toi` trong ví dụ và phân biệt với phương thức đọc thành phần do compiler tạo.

### 6. Tự làm và kiểm tra

Thử `new Canh("An", "Dung")` nhưng giữ nguyên điều kiện. Có in An không? Sau đó xem `Task.Status.CANCELLED.finished()` trả gì.

**Lời giải**

Cạnh đã đảo có đích Dung, nên điều kiện sai và không in dòng nào. Trong [`finished`](../graph-server/src/main/java/vn/graphplatform/task/model/Task.java#L38), CANCELLED khác cả NEW lẫn RUNNING nên trả true. Một việc đã kết thúc có thể bị hủy hoặc thất bại.

[↑ Mục lục](#muc-luc) · [Đọc sâu 04 · Mô hình đối tượng, kiểu dữ liệu và cách thiết kế API Java](#sau-04) · [Bài 05 →](#collections)

---

<a id="collections"></a>

## Bài 05 · Chọn List, Set hay Map để lưu hàng xóm

### 1. Bài toán

An trỏ tới Bình. Giả sử bài tập bổ sung thêm một lần nối từ An đến Bình. Ta cần báo hai con số, tổng số lần nối và số người khác nhau. Giữ dữ liệu thế nào để trả lời được cả hai?

### 2. Khái niệm cần biết

`List` là danh sách cho phép lặp. `Set` là tập hợp mà cùng một giá trị chỉ được tính một lần. `Map` tra một giá trị bằng khóa. Đọc `Map<String, List<String>>` từ trong ra ngoài. `List<String>` là danh sách tên, cả Map tra danh sách ấy bằng một chuỗi tên nguồn.

Phần trong dấu `< >` là thông tin kiểu. Nhờ nó, trình biên dịch có thể phát hiện nếu ta đưa một số nguyên vào danh sách tên. Đây là một cách dùng **generics**.

### 3. Ví dụ đầu vào

Lưu **`HangXom.java`**. Ta chỉ dùng hai lần nối minh họa, không sửa dữ liệu năm người.

```java
import java.util.*;

public class HangXom {
    public static void main(String[] args) {
        Map<String, List<String>> di = new HashMap<>();
        List<String> ds = new ArrayList<>();
        di.put("An", ds);
        ds.add("Bình");
        ds.add("Bình");
        List<String> cuaAn = di.get("An");
        System.out.println(cuaAn.size());
        System.out.println(new HashSet<>(cuaAn).size());
    }
}
```

### 4. Theo dõi từng bước

| Sau câu lệnh | Điều nhìn thấy qua `di.get("An")` | Lý do |
|---|---|---|
| Tạo Map, chưa put | null | Chưa có khóa An |
| `di.put("An", ds)` | `[]` | Map giữ tham chiếu tới danh sách rỗng |
| Thêm Bình lần đầu vào ds | `[Bình]` | ds và giá trị trong Map cùng trỏ một danh sách |
| Thêm Bình lần nữa | `[Bình, Bình]` | List chấp nhận hai phần tử bằng nhau |
| Tạo HashSet từ danh sách | Danh sách vẫn có hai phần tử | Tập hợp mới chỉ còn một tên |

Chương trình in 2 rồi 1. Có khác biệt giữa thiếu khóa và có khóa với danh sách rỗng. Muốn biểu diễn Em đã tồn tại nhưng không đi tới đâu, hãy tạo một mục cho Em với danh sách rỗng.

### 5. Đối chiếu mã nguồn

Đọc [chương trình BuoiDau ở phần thực hành](#sau-03). `computeIfAbsent` tra theo tên, nếu chưa có danh sách thì gọi hàm tạo danh sách rồi lưu nó. Đọc `k -> new ArrayList<>()` là “nhận một khóa, tạo và trả một danh sách mới”. Đó là biểu thức lambda.

So với `Reach.union` (bản cũ, `compat/auth/rights/Reach.java#L30`). Người viết tạo một HashSet mới rồi thêm các nhãn của tập thứ hai. Cùng một quyền được khai báo hai lần không cần tạo hai nhãn.

### 6. Tự làm và kiểm tra

Thêm `ds.clear()` ngay sau lần in đầu và dự đoán hai kết quả. Nếu muốn giữ danh sách ở thời điểm đầu, đổi dòng tạo `cuaAn` thế nào?

**Lời giải**

In 2 rồi 0 vì `cuaAn` và `ds` cùng trỏ đến một danh sách. Dùng `List.copyOf(di.get("An"))` để lấy bản sao cấu trúc tại thời điểm đó. Khi xóa ds, bản sao vẫn giữ hai chuỗi và HashSet của nó vẫn có một tên.

[↑ Mục lục](#muc-luc) · [Đọc sâu 05 · Collections, generics, lambda, ngoại lệ và I/O](#sau-05) · [Bài 06 →](#dong-thoi)

---

<a id="dong-thoi"></a>

## Bài 06 · Hai luồng cùng tăng một số, vì sao mất một lần tăng?

### 1. Bài toán

Ở bài 3, một vòng lặp đếm hai lần An. Nếu giao mỗi lần đếm cho một luồng rồi cả hai cập nhật cùng biến `dem`, kết quả có luôn bằng 2 không?

### 2. Khái niệm cần biết

**Luồng** là một trình tự thực hiện lệnh trong chương trình. Hai luồng có thể cùng truy cập một đối tượng. Khi cả hai cùng sửa một trường, thứ tự xen kẽ giữa các bước nhỏ có thể quyết định kết quả.

`dem++` nhìn như một thao tác nhưng phải đọc số hiện tại, tính số mới rồi ghi lại. **Nguyên tử** nghĩa là thao tác được các bên liên quan quan sát như một lần thay đổi không bị chen ngang.

### 3. Ví dụ đầu vào

Giả sử đối tượng dùng chung có một trường `int dem = 0`. Luồng A đếm cạnh Chi → An, luồng B đếm cạnh Dung → An. Cả hai đã quyết định cần tăng đếm. Đây là một lịch có thể xảy ra.

### 4. Theo dõi từng bước

| Thời điểm | Luồng A | Luồng B | Giá trị chung |
|---|---|---|---:|
| 1 | Đọc 0 | | 0 |
| 2 | | Đọc 0 | 0 |
| 3 | Tính 0 + 1 và ghi 1 | | 1 |
| 4 | | Tính từ bản 0 đã đọc, ghi 1 | 1 |

A và B đều chạy xong, nhưng kết quả chỉ là 1. Thêm `volatile` cho trường làm thay đổi quy tắc nhìn thấy lần ghi giữa các luồng. Nó vẫn cho phép cả hai đọc 0 trước khi có ai ghi.

Nếu chỉ cần tăng một bộ đếm, hai luồng có thể gọi `incrementAndGet()` trên cùng một `AtomicInteger`. Nếu phải giữ nhất quán nhiều việc liên tiếp, cần xác định cả đoạn phải bảo vệ.

### 5. Đối chiếu mã nguồn

Xem `AuthObjects.change` (bản cũ, `compat/auth/rights/AuthObjects.java#L75`). `synchronized (turn)` yêu cầu lấy khóa gắn với đúng đối tượng turn. Trong một instance, hai lời gọi cùng dùng turn sẽ lần lượt lấy danh sách không gian, thực hiện thay đổi và dựng lại vai trò. Việc dựng lại cần nhìn thấy bộ dữ liệu vừa sửa. Chỉ khóa thao tác cuối có thể để hai lần sửa xen nhau.

Đọc tiếp [`concurrentUpdatesAreNotLost`](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java#L180). Tám luồng, mỗi luồng tăng 50 lần, kỳ vọng 400. Test này bảo vệ dữ liệu trong kho bằng khóa của giao dịch. Phân biệt nơi đặt khóa Java với nơi khóa dữ liệu lưu trữ.

### 6. Tự làm và kiểm tra

Nếu mỗi lần vào phương thức lại tạo `Object turn = new Object()` rồi `synchronized (turn)`, hai lần gọi có còn chờ nhau do khóa này không?

**Lời giải**

Không. Mỗi lần gọi giữ một đối tượng khác. Hai luồng chỉ tranh nhau khi cùng cần một khóa. Trong `AuthObjects` (bản cũ, `compat/auth/rights/AuthObjects.java#L52`) turn là trường của instance dùng chung. Cơ chế này chỉ có hiệu lực giữa các bên dùng chính đối tượng ấy trong một JVM.

[↑ Mục lục](#muc-luc) · [Đọc sâu 06 · Luồng, Java Memory Model và vòng đời công việc](#sau-06) · [Bài 07 →](#spring)

---

<a id="spring"></a>

## Bài 07 · Spring tạo đối tượng và đưa nó vào constructor bằng cách nào?

### 1. Bài toán

Một lớp cần đọc danh sách tên để trả số người. Hôm nay tên nằm trong bộ nhớ, ngày mai lấy từ file. Ta có thể đổi nơi đọc mà giữ nguyên cách đếm không?

### 2. Khái niệm cần biết

**Interface** quy định việc bên cung cấp làm được. Trong ví dụ, mọi nguồn đều có phương thức `doc()` trả danh sách tên. Đối tượng đếm cần một nguồn để làm việc, nên ta gọi nguồn là **phụ thuộc** của nó.

**Constructor** là phần được gọi khi tạo đối tượng. Truyền nguồn vào constructor từ bên ngoài gọi là tiêm phụ thuộc, hay **DI**. Spring có một bộ phận giữ mô tả, tạo và kết nối các đối tượng, gọi là **container**. Mỗi đối tượng được container quản lý là một **bean**. Khi giao quyền tổ chức việc tạo đối tượng cho bên ngoài, ta đang áp dụng nguyên lý **IoC**.

### 3. Ví dụ đầu vào

Đọc hai đoạn sau cạnh nhau. Chúng là các phần của [WiringTest hoàn chỉnh](#sau-07).

```java
interface Nguon { List<String> doc(); }

record Dem(Nguon nguon) {
    int soDong() { return nguon.doc().size(); }
}
```

Viết tay trong một phương thức Java, ta tự thực hiện hai bước.

```java
Nguon n = () -> List.of("An", "Bình");
Dem d = new Dem(n);
```

`() -> ...` là cách viết phần thân cho `doc()`, một phương thức không nhận tham số. Danh sách chỉ được tạo khi gọi `doc()`. Bây giờ tách hai bước tạo đối tượng thành hai phương thức cho Spring.

```java
@Bean Nguon nguon() { return () -> List.of("An", "Bình"); }
@Bean Dem dem(Nguon nguon) { return new Dem(nguon); }
```

### 4. Theo dõi từng bước

1. Test đăng ký lớp cấu hình với `AnnotationConfigApplicationContext`. Spring đọc `@Bean`, ghi nhận cách tạo hai kiểu Nguon và Dem. Annotation là thông tin gắn với mã mà một thành phần như Spring sẽ đọc.
2. Muốn gọi `dem(...)`, Spring phải tìm một đối tượng đúng kiểu `Nguon`. Có đúng một ứng viên là kết quả của `nguon()`.
3. Spring truyền đối tượng đó vào tham số. Trong thân `dem`, lệnh `new Dem(nguon)` vẫn là Java bình thường.
4. Test lấy bean bằng `ctx.getBean(Dem.class)`. Khi gọi `soDong()`, nguồn trả hai tên, `size()` cho 2. Việc tạo bean đã xong trước lúc thực hiện phép đếm.
5. Kiểm tra `isSameAs` trong test. Hai lần lấy bean Dem theo phạm vi mặc định trong context này cho cùng một đối tượng. Hai đối tượng riêng cùng trả 2 chưa đủ chứng minh điều đó.

### 5. Đối chiếu mã nguồn

Đọc constructor TasksApi (bản cũ, `compat/task/TasksApi.java#L49`) theo đúng cách ấy. Lớp cần GraphService, TaskService, AlgorithmService và JsonMapper. Trong `this.tasks = tasks`, bên trái là trường của đối tượng đang tạo, bên phải là tham số do Spring truyền vào. Khi có một constructor duy nhất, Spring có thể chọn constructor đó dù không ghi `@Autowired`.

Lần theo tham số thứ hai đến [`TaskService`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java). `@Service` giúp Spring tìm lớp này khi quét package. Constructor của nó lại cần TaskRepository, Permissions và nơi phát sự kiện. Dừng ở đây và tự vẽ hai mũi tên `TasksApi → TaskService → TaskRepository`.

### 6. Tự làm và kiểm tra

Nếu bỏ `@Bean` trước `nguon()` mà giữ nguyên `dem(...)`, lỗi xuất hiện khi khởi tạo context hay khi gọi `soDong()`? Nếu chỉ đổi danh sách thành ba tên thì sao?

**Lời giải**

Với cấu hình riêng của WiringTest, context không tạo được Dem vì thiếu Nguon khi khởi tạo bean mặc định. Chưa có cơ hội gọi soDong. Nếu vẫn có bean và đổi thành ba tên, context tạo thành công, soDong trả 3. Test cũ đòi 2 sẽ thất bại ở câu kiểm tra giá trị.

[↑ Mục lục](#muc-luc) · [Đọc sâu 07 · Spring Framework từ Java thuần tới IoC, bean và AOP](#sau-07) · [Bài 08 →](#boot)

---

<a id="boot"></a>

## Bài 08 · Từ main của Spring Boot tới lúc có thể nhận yêu cầu

### 1. Bài toán

Vì sao trong `GraphPlatformApplication.main` không thấy `new TasksApi(...)` mà ứng dụng vẫn có thể nhận yêu cầu xem tác vụ? Nếu tắt API tương thích, đoạn nào quyết định lớp đó có được đăng ký?

### 2. Khái niệm cần biết

Bài 7 tự tạo một context và đưa lớp cấu hình cho Spring. **Spring Framework** cung cấp cơ chế quản lý đối tượng đó. **Spring Boot** giúp khởi động ứng dụng, đọc cấu hình và chọn các thành phần phù hợp với thư viện và cấu hình đang có.

**Quét package** là tìm lớp được đánh dấu để đăng ký. **Điều kiện** quyết định một cấu hình có được áp dụng không. **Ánh xạ HTTP** là quy tắc chọn phương thức Java khi nhận một yêu cầu có địa chỉ và cách gọi cụ thể.

### 3. Ví dụ đầu vào

Mở [`GraphPlatformApplication`](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java#L12). Ba dòng đáng chú ý trong các file khác nhau được đặt cạnh nhau dưới đây.

```text
GraphPlatformApplication.main     SpringApplication.run(GraphPlatformApplication.class, args)
TasksApi                          @CompatApi
CompatApi                         @RestController
                                  @ConditionalOnBooleanProperty(
                                      name = "graph.compat.enabled", matchIfMissing = true)
```

Giả sử dùng cấu hình có hiệu lực `graph.compat.enabled=true` và các phụ thuộc đều sẵn sàng.

### 4. Theo dõi từng bước

| Khi nào | Bộ phận làm việc | Kết quả cần có trước bước sau |
|---|---|---|
| JVM gọi main | SpringApplication | Chuẩn bị cấu hình và context cho ứng dụng |
| Đọc lớp gốc | `@SpringBootApplication` | Vùng quét mặc định bắt đầu ở `vn.graphplatform`, bao gồm `compat.task` |
| Xét lớp TasksApi | Spring đọc cả các annotation bên trong `@CompatApi` | Điều kiện đúng nên có định nghĩa controller |
| Tạo đối tượng | Container giải quyết constructor như bài 7 | Có TasksApi và những service nó cần |
| Chuẩn bị xử lý HTTP | Spring MVC nhận biết các phương thức xử lý | Có thể chọn `list` hay `get` khi có request phù hợp |

Bảng trên là thứ tự phụ thuộc về mặt ý nghĩa. Các bước khởi tạo nội bộ có thể xen kẽ. Chưa có truy vấn lấy tác vụ số 42 chỉ vì server vừa khởi động.

### 5. Đối chiếu mã nguồn

Mở `CompatApi` (bản cũ, `compat/CompatApi.java#L11`) rồi đọc `TasksApi` (bản cũ, `compat/task/TasksApi.java#L35`). `@CompatApi` là annotation do chính dự án định nghĩa, kết hợp controller và điều kiện cấu hình. Nếu chỉ nhìn TasksApi, bạn dễ bỏ sót điều kiện nằm ở file kia.

Ở [`GraphPlatformApplication`](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java#L12), `@ConfigurationPropertiesScan` tìm các lớp nhận nhóm cấu hình. `@EnableScheduling` cho phép Spring xử lý công việc có lịch. Chúng có mục đích riêng, không phải thứ biến `TasksApi` thành controller.

### 6. Tự làm và kiểm tra

Lập bảng ba trường hợp thuộc tính cuối cùng là true, false, hoặc hoàn toàn thiếu. Khi false, có thể kết luận toàn bộ module task dừng chạy không?

**Lời giải**

True thì cho qua, false thì bỏ qua bean có điều kiện này. Thiếu vẫn cho qua vì `matchIfMissing = true`. Điều kiện đặt ở lớp API tương thích. [`TaskService`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java) là service độc lập, nên chưa có căn cứ kết luận tác vụ nền bị tắt. Khi không vào được breakpoint controller, kiểm tra cấu hình có hiệu lực trước khi tìm lỗi SQL.

[↑ Mục lục](#muc-luc) · [Đọc sâu 08 · Spring Boot khởi động, cấu hình và kết nối các thư viện](#sau-08) · [Bài 09 →](#mvc)

---

<a id="mvc"></a>

## Bài 09 · Theo một yêu cầu HTTP vào đúng phương thức TasksApi.list

### 1. Bài toán

Giao diện cần hai tác vụ thành công gần nhất của đồ thị hoc. Với một URL có nhiều đoạn, Spring lấy giá trị nào cho từng biến Java? Tại sao có lúc danh sách rỗng, có lúc lại báo lỗi?

### 2. Khái niệm cần biết

**HTTP request** là yêu cầu từ máy khách. `GET` yêu cầu đọc. **Path** là phần đường dẫn xác định tài nguyên. Sau dấu hỏi là **query string** gồm các tham số. **Controller** nhận những giá trị đó và gọi mã nghiệp vụ. Spring MVC phụ trách nối HTTP với phương thức Java. **JSON** biểu diễn kết quả bằng trường, giá trị và danh sách.

Bài 9–10 giả sử có đồ thị `hoc`, đã bật API tương thích và người gọi có quyền xem toàn bộ. Các ID 43, 42, 41 là số minh họa. Bạn sẽ có bài test tự tạo dữ liệu ở cuối bài.

### 3. Ví dụ đầu vào

```http
GET /api/hugegraph/graphspaces/DEFAULT/graphs/hoc/tasks?status=success&limit=2&page=
```

Đọc các tham số trong chữ ký list (bản cũ, `compat/task/TasksApi.java#L56`).

| Đầu vào | Java nhận | Vì sao |
|---|---|---|
| `DEFAULT` và `hoc` | `space` và `graph` | `@PathVariable` lấy hai đoạn trong đường dẫn |
| `status=success` | Chuỗi `"success"` | `@RequestParam` lấy tham số sau dấu hỏi |
| Không truyền ids | `ids == null` | Tham số danh sách không bắt buộc |
| `limit=2` | Số nguyên kiểu long có giá trị 2 | MVC đổi chữ trên URL sang kiểu Java |
| `page=` | Chuỗi rỗng | Có yêu cầu nhận mốc đi tiếp, bắt đầu từ đầu |

### 4. Theo dõi từng bước

1. `Api` (bản cũ, `common/Api.java#L7`) cho phần gốc `/api/hugegraph`. `Paths` (bản cũ, `compat/Paths.java#L11`) ghép không gian và đồ thị. `@RequestMapping` thêm `/tasks`. `@GetMapping` không có `/{id}` chọn list. Yêu cầu đọc một ID riêng sẽ đi phương thức get.
2. Qua các kiểm tra quyền, `graphs.get(space, graph)` lấy đối tượng Graph. Từ giờ ta có ID nội bộ của đồ thị để lọc tác vụ.
3. Vì `ids == null`, bỏ qua nhánh `tasks.some`. `number` (bản cũ, `compat/Listing.java#L68`) đổi trang rỗng thành mốc ban đầu rất lớn. `withNext` (bản cũ, `compat/Listing.java#L30`) đổi 2 thành **3** để biết có trang sau hay không.
4. `find` (bản cũ, `compat/task/TasksApi.java#L71`) đổi `"success"` thành `"SUCCESS"`, so với enum rồi gọi `tasks.older`. Bài 10 tính phần truy vấn và trả trang.
5. `brief` đổi mỗi Task sang các trường hiển thị. Cụm `TasksApi::brief` là cách chuyển phương thức này cho hàm khác sử dụng. `task_status` được chuyển về chữ thường.

### 5. Đối chiếu mã nguồn

Mở [bài test DocTrangTest](#lab-trang). Trong IDE, đặt điểm dừng tại `TasksApi` (bản cũ, `compat/task/TasksApi.java#L61`), `TasksApi` (bản cũ, `compat/task/TasksApi.java#L73`) và [`TaskService`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java). Quan sát `ids`, `page`, `name`, `before`, `limit` ở từng khung gọi. Chú ý cùng tên `limit` nhưng có lúc bằng 2, có lúc bằng 3.

Nếu muốn chạy test có sẵn trước, dùng `mvn "-Dtest=QueriesTest#jobs" test` trong graph-server. `QueriesTest` (bản cũ, `compat/QueriesTest.java#L97`) đi vào **get theo ID**, nên đặt điểm dừng ở `TasksApi` (bản cũ, `compat/task/TasksApi.java#L85`) cho test ấy.

### 6. Tự làm và kiểm tra

Giữ quyền và đồ thị hợp lệ. Gọi lần lượt với `status=queued` và `status=sai`. Vì sao hai giá trị đều không có trong [enum nội bộ](../graph-server/src/main/java/vn/graphplatform/task/model/Task.java) mà kết quả khác nhau?

**Lời giải**

QUEUED có trong danh sách trạng thái mà giao thức tương thích công nhận. Không có enum nội bộ khớp nên find trả danh sách rỗng. SAI không có trong danh sách được công nhận nên bị từ chối với HTTP 400. Hai trường hợp được kiểm tra ở cuối DocTrangTest.

[↑ Mục lục](#muc-luc) · [Đọc sâu 09 · Từ React qua HTTP, Servlet và Spring MVC tới JSON](#sau-09) · [Bài 10 →](#jdbc)

---

<a id="jdbc"></a>

## Bài 10 · Tại sao muốn lấy hai tác vụ, SQL lại đọc ba dòng?

### 1. Bài toán

Tiếp tục bài 9. Giả sử đồ thị hoc có ID nội bộ 7. Ta muốn trả hai tác vụ thành công gần nhất và cho người dùng biết còn trang sau không. Nếu SQL chỉ trả hai dòng, ta biết được điều gì về dòng thứ ba?

### 2. Khái niệm cần biết

**SQL** diễn tả cần lấy những hàng nào trong bảng. **JDBC** là API Java để truyền câu lệnh và đọc kết quả SQL. **Repository** đóng gói thao tác đó thành các phương thức Java. Spring Data JDBC tạo đối tượng thực hiện interface repository dựa trên khai báo và câu SQL của dự án.

**Mốc phân trang** ở đây là ID cuối cùng đã trả. Bài này sắp ID giảm dần, nên trang sau chỉ lấy ID nhỏ hơn mốc.

### 3. Ví dụ đầu vào

Giả sử chỉ có năm hàng dưới đây, người xem được đọc mọi tác vụ của graph 7.

| id | graph_id | status | Kết quả lọc trang đầu |
|---:|---:|---|---|
| 45 | 8 | SUCCESS | Loại vì khác đồ thị |
| 44 | 7 | FAILED | Loại vì khác trạng thái |
| 43 | 7 | SUCCESS | Giữ |
| 42 | 7 | SUCCESS | Giữ |
| 41 | 7 | SUCCESS | Giữ để biết có trang tiếp |

Rút gọn câu SQL thật sau khi thay các điều kiện đã biết. Mốc đầu tiên đủ lớn để giữ cả ba ID nên được lược đi ở đây.

```sql
SELECT id, status
FROM task
WHERE graph_id = 7 AND status = 'SUCCESS'
ORDER BY id DESC
LIMIT 3
```

### 4. Theo dõi từng bước

1. `WHERE` giữ ba hàng cùng khớp hai điều kiện. `ORDER BY ... DESC` xếp 43 trước 42 rồi 41. `LIMIT 3` giữ tối đa ba hàng sau khi xếp.
2. Controller muốn hai hàng. Vì `3 > 2`, `Listing.of` (bản cũ, `compat/Listing.java#L60`) biết còn trang sau. Nó chỉ lấy 43 và 42 để hiển thị.
3. Mốc là chuỗi `"42"`, lấy từ ID cuối đã **hiển thị**. Nếu dùng 41 làm mốc, hàng 41 sẽ biến mất giữa hai trang.
4. Lần sau truyền `page=42`. Điều kiện `id < 42` chỉ giữ 41. Vì không thừa hàng, trường page trả về null.

```json
{"tasks":[{"id":43,"task_status":"success"},{"id":42,"task_status":"success"}],"page":"42"}
```

JSON trên chỉ giữ các trường phục vụ bài. Tác vụ thật còn tên, tiến độ và thời gian.

### 5. Đối chiếu mã nguồn

Đi theo [`older`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java) → [`@Query`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java) → `of` (bản cũ, `compat/Listing.java#L60`). Phần `:creator` là chỗ gắn giá trị từ Java. Nếu người gọi chỉ xem được một phần đồ thị, [`creator`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java) trả tên người gọi để lọc thêm. Tại SQL, `null as result` giúp danh sách tránh tải kết quả có thể rất lớn.

Trong [DocTrangTest](#lab-trang), so `ids[1]` với trường page của trang đầu. ID thật do cơ sở dữ liệu sinh, không cần đúng số 42.

### 6. Tự làm và kiểm tra

Giữa hai lượt, có thêm tác vụ thành công ID 46 ở graph 7. Hỏi tiếp với `page=42` có thấy 46 không? Nếu đổi `<` thành `<=` thì hàng nào bị lặp?

**Lời giải**

46 lớn hơn 42 nên không có ở trang sau. Đọc mới từ đầu để thấy nó. Với dấu `<=`, 42 xuất hiện cả ở cuối trang đầu và đầu trang kế. Mốc này tránh lệch do chèn ID lớn hơn, nhưng trạng thái của hàng cũ vẫn có thể thay đổi giữa hai yêu cầu.

[↑ Mục lục](#muc-luc) · [Đọc sâu 10 · SQL, JDBC, Spring Data, Flyway và giao dịch](#sau-10) · [Bài 11 →](#security)

---

<a id="security"></a>

## Bài 11 · Đọc Reach.java để tính một người thật sự được sửa nhãn nào

### 1. Bài toán

Giả sử nhóm nhân viên được đọc hai loại đỉnh `người` và `công ty`. Một khai báo khác đề nghị cho sửa `người` và `lương`. Dự án sẽ giữ quyền sửa loại nào? Hãy trả lời trước khi mở mã.

### 2. Khái niệm cần biết

**Xác thực** trả lời ai đang gọi. **Phân quyền** quyết định người ấy được làm gì trên dữ liệu nào. Bài này giả sử đã biết người gọi. Ta chỉ xét cách phần tương thích chuyển khai báo thành phạm vi quyền của dự án.

`Reach` mang **hai** tập tên, một tập cho loại đỉnh và một tập cho loại cạnh. `Set.of()` là tập trống, không có loại nào. Riêng trong lớp này, `null` được quy ước là mọi loại. Đừng áp dụng quy ước đó cho mọi biến null trong Java.

**Hợp** hai tập giữ tên xuất hiện ở ít nhất một bên. **Giao** hai tập chỉ giữ tên có mặt ở cả hai bên. Ta hợp các khai báo cùng loại quyền rồi giao phạm vi ghi với phạm vi đọc.

### 3. Ví dụ đầu vào

Giữ nguyên đồ thị năm người để học dữ liệu. Bài phân quyền này dùng thêm tên nhãn minh họa, không thêm người hay cạnh vào đồ thị.

```text
READ  VERTEX  người
READ  VERTEX  công ty
WRITE VERTEX  người|lương
```

Dấu gạch đứng nối hai tên. `Resource.labels` (bản cũ, `compat/auth/rights/Resource.java#L75`) chuyển chúng thành tập hợp. Không dòng nào khai báo EDGE nên tập cạnh để trống.

### 4. Theo dõi từng bước

| Dòng Java cần hiểu | Trạng thái phần đỉnh sau lệnh |
|---|---|
| `Reach reach = NONE` | ∅ |
| Hợp khai báo đọc thứ nhất | {người} |
| Hợp khai báo đọc thứ hai | {người, công ty} |
| Tính riêng phạm vi ghi đề nghị | {người, lương} |
| `ghi.within(doc)` | {người} |

Đọc `common` (bản cũ, `compat/auth/rights/Reach.java#L37`) trên hai tập cụ thể. `new HashSet<>(a)` sao chép tập ghi vào biến both. `both.retainAll(b)` xóa những tên không có bên đọc. Tên lương bị xóa khỏi bản sao. Tập ghi đề nghị ban đầu vẫn còn hai tên.

Đọc thêm `vertex ? union(...) : reach.vertices` ở dòng 17. Phần trước dấu hỏi là điều kiện. Nếu tài nguyên áp dụng cho đỉnh thì tính hợp, nếu không thì giữ tập đỉnh đang có. Cùng cách đọc cho phần cạnh.

### 5. Đối chiếu mã nguồn

Đi từ `RightsCompiler.add` (bản cũ, `compat/auth/rights/RightsCompiler.java#L39`) đến `Reach.of` (bản cũ, `compat/auth/rights/Reach.java#L12`) rồi `within` (bản cũ, `compat/auth/rights/Reach.java#L26`). Đặt điểm dừng ở `retainAll`, xem a, b và both trước và sau một lần Step Over. Dùng [PhamViTest](#lab-quyen) cho đúng dữ liệu bài này.

Test có sẵn `works` (bản cũ, `compat/auth/DeclaredRightsTest.java#L102`) kiểm tra một tình huống rộng hơn. Dù quyền đọc cạnh là mọi loại, cạnh đi vào đỉnh lương bị ẩn vẫn không xuất hiện. Tính tập nhãn ở Reach mới là một phần của việc xác định dữ liệu nhìn thấy.

### 6. Tự làm và kiểm tra

Nếu quyền đọc là mọi loại đỉnh, còn quyền ghi vẫn là `người|lương` thì kết quả là gì? Nếu thay quyền đọc bằng `Reach.NONE` thì sao?

**Lời giải**

Mọi loại được biểu diễn bằng null. Trong common, khi b là null thì trả a, cả hai nhãn được giữ. Với tập đọc rỗng, không tên nào được giữ, kết quả là NONE. Nếu dự đoán ngược, hãy so hai nhánh null với lệnh retainAll ở cuối phương thức.

[↑ Mục lục](#muc-luc) · [Đọc sâu 11 · Spring Security, session, token và quyền đến từng nhãn](#sau-11) · [Bài 12 →](#buoi-dau)

---

<a id="buoi-dau"></a>

## Bài 12 · Theo một thay đổi quyền từ lúc bắt đầu đến khi chốt SQL

### 1. Bài toán

Bài 11 mới tính quyền trong bộ nhớ. Nếu lưu khai báo mới thành công nhưng dựng lại vai trò thất bại, người dùng có thể nhìn thấy khai báo mới mà quyền thực tế vẫn cũ. Code đặt hai thao tác vào cùng đơn vị công việc bằng cách nào?

### 2. Khái niệm cần biết

**Giao dịch** cho phép nhóm nhiều thay đổi dữ liệu. **Commit** là chốt các thay đổi trong phạm vi giao dịch. **Rollback** là hủy những thay đổi chưa chốt. Spring có thể bao công việc bằng `@Transactional` hoặc cho người viết gọi `TransactionTemplate.execute` trực tiếp.

Trong Java, `Supplier<T>` là một đối tượng có phương thức `get()` trả kết quả kiểu T. Ở đây tác giả truyền vào **việc sẽ làm** để AuthObjects chọn lúc gọi nó. `T` là kiểu kết quả của công việc, có thể khác nhau giữa các lần dùng.

### 3. Ví dụ đầu vào

Đọc đoạn trong `AuthObjects` (bản cũ, `compat/auth/rights/AuthObjects.java#L75`). Giả sử chỉ đổi nhóm nhân viên ở không gian DEFAULT, transaction này bắt đầu mới, dữ liệu thay đổi đều dùng cùng giao dịch SQL.

```java
synchronized (turn) {
    return transaction.execute(_ -> {
        List<String> affected = List.copyOf(spaces.get());
        T done = work.get();
        affected.forEach(this::rebuild);
        return done;
    });
}
```

Dấu gạch dưới là tham số lambda không được dùng. `this::rebuild` nghĩa là với mỗi tên không gian s, gọi `this.rebuild(s)`.

### 4. Theo dõi từng bước

1. Lấy khóa turn. Theo bài 6, một lời gọi khác dùng cùng khóa phải chờ.
2. Vào execute. `spaces.get()` tìm nơi chịu tác động **trước** khi sửa. Nếu sắp xóa một liên hệ, sau khi xóa có thể không tra lại được không gian cũ qua liên hệ đó.
3. `work.get()` thực hiện thay đổi. `done` chỉ giữ kết quả trả về, chưa phải bằng chứng giao dịch đã commit.
4. `rebuild` (bản cũ, `compat/auth/rights/AuthObjects.java#L104`) gom người theo nhóm, gọi RightsCompiler của bài 11 để tính quyền rồi gọi `roles.replace`.
5. Nếu toàn bộ thành công, giao dịch mới có thể chốt. Nếu bước 4 ném RuntimeException ra khỏi callback, Spring quay lui giao dịch này. Khóa turn được thả khi rời khối synchronized.

Khóa giải quyết thứ tự hai lần gọi trong JVM. Giao dịch giải quyết việc các thay đổi SQL cùng thành công hoặc được quay lui. Một cơ chế riêng lẻ không làm cả hai việc.

### 5. Đối chiếu mã nguồn

Chạy `mvn "-Dtest=DeclaredRightsTest#works" test`. Đặt điểm dừng ở dòng tạo affected (bản cũ, `compat/auth/rights/AuthObjects.java#L78`) và dòng tạo grants (bản cũ, `compat/auth/rights/AuthObjects.java#L109`). Dùng Step Over để chạy xong một dòng và quan sát biến. Tránh gọi lại `work.get()` trong cửa sổ tính biểu thức vì thao tác đó có thể sửa dữ liệu lần nữa.

Tiếp theo, [buổi debug tạo đồ thị](#sau-12) dùng `GraphService.create` và `@Transactional`. Trường hợp ấy còn tạo thư mục RocksDB nên cần thêm cơ chế dọn nếu SQL thất bại.

### 6. Tự làm và kiểm tra

Đổi giả thiết. Trong `work.get()` có thêm một lệnh ghi file thành công, sau đó rebuild ném lỗi. Có thể kết luận file đã tự biến mất khi SQL rollback không?

**Lời giải**

Không. Lệnh ghi file không tham gia giao dịch SQL này. Cần cơ chế riêng cho file, chẳng hạn chỉ công bố sau commit hoặc đăng ký dọn phần tạo dở. Xem [`newStore`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java) để tìm ví dụ của dự án.

[↑ Mục lục](#muc-luc) · [Đọc sâu 12 · Một yêu cầu tạo đồ thị đi xuyên qua các module](#sau-12) · [Bài 13 →](#du-lieu)

---

<a id="du-lieu"></a>

## Bài 13 · Một file CSV có hai người, tại sao chỉ nhập được một?

### 1. Bài toán

Trong [`importsAFile`](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java#L133), bản xem trước hiển thị cả An và Bình. Kết quả chạy báo SUCCESS nhưng chỉ có một đỉnh được nhập. Đọc số nào để biết Bình đã đi đâu?

### 2. Khái niệm cần biết

**Nguồn dữ liệu** cho biết dữ liệu đến từ đâu và đọc thế nào. **Ánh xạ** quy định lấy cột nào làm mã, cột nào thành thuộc tính của đỉnh. **Lần chạy** giữ trạng thái và số liệu thực tế của một lượt nhập. Vì vậy, đọc được văn bản ở một ô chưa đảm bảo chuyển ô đó thành số nguyên được.

### 3. Ví dụ đầu vào

Đây là dữ liệu của test nhập file, tách biệt ví dụ năm người. Đã bỏ ký tự đánh dấu mã hóa ở đầu file để dễ đọc.

```csv
mã;tuổi
An;30
Bình;già
```

Dòng 1 chứa tên cột. Dấu chấm phẩy ngăn cột. Cột mã định danh người, cột tuổi phải có kiểu INT, tức số nguyên.

### 4. Theo dõi từng bước

| Giai đoạn | An | Bình |
|---|---|---|
| Đọc CSV | Hai ô An và 30 | Hai ô Bình và già |
| Xem trước | Hiển thị được | Hiển thị được |
| Chuyển tuổi thành số nguyên | Nhận 30 | Gặp lỗi ở dòng 3 |
| Ghi và xuất | Tạo được đỉnh An | Có dòng mô tả lỗi, không tạo đỉnh Bình từ dòng này |

Ở cấu hình test này, công việc xử lý xong và được phép tiếp tục khi có dòng hỏng. Kết quả phải đọc đồng thời `status = SUCCESS`, `rows_failed = 1`, `vertices = 1`. File lỗi ghi dòng 3 vì dòng tiêu đề cũng chiếm một dòng.

### 5. Đối chiếu mã nguồn

Mở [lời gọi preview](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java) → [gửi yêu cầu chạy](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java) → [đọc lỗi](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java) → [xuất kết quả](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java). Chạy `mvn "-Dtest=IngestApiTest#importsAFile" test` để đối chiếu.

[`DatasourceService`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) quản lý cấu hình nguồn. [`Importer`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java) xử lý từng dòng qua RowWriter. [`ExportController`](../graph-server/src/main/java/vn/graphplatform/ingest/export/web/ExportController.java) xuất dữ liệu đã có trong đồ thị. Nếu lỗi chỉ xuất hiện lúc chuyển tuổi, kiểm tra ánh xạ và dòng nguồn trước khi sửa phần xuất file.

### 6. Tự làm và kiểm tra

Trong **một lần nhập mới trên đồ thị trống**, sửa duy nhất `Bình;già` thành `Bình;31`. Giữ nguyên schema và mọi điều kiện khác. Bạn dự đoán ba trường kết quả nào? Vì sao không sửa thẳng test rồi mong nó vẫn xanh?

**Lời giải**

Dự kiến SUCCESS, 0 dòng lỗi, 2 đỉnh. Các kiểm tra cũ cố ý đòi một dòng hỏng, nội dung lỗi cho Bình và file chỉ có An. Khi sửa đầu vào phải viết ca mới với các dự đoán mới. Giữ test cũ để còn phát hiện lỗi xử lý dữ liệu xấu.

[↑ Mục lục](#muc-luc) · [Đọc sâu 13 · Nghiên cứu năm file ingest và tối ưu một API có thật](#sau-13) · [Bài 14 →](#schema)

---

<a id="schema"></a>

## Bài 14 · Tạo kiểu người khác gì với tạo một người tên An?

### 1. Bài toán

Vì sao biết một cột tên tuổi vẫn chưa đủ để lưu dữ liệu? Tạo nhãn người xong, đã có đỉnh An trong kho chưa?

### 2. Khái niệm cần biết

**Schema đồ thị** là bộ quy tắc mô tả dữ liệu hợp lệ. **Nhãn** cho biết một đỉnh hay cạnh thuộc loại nào. **Thuộc tính** là cặp tên và giá trị trên một phần tử. **ID** giúp tìm lại đúng phần tử. ID, nhãn và thuộc tính có ba vai trò riêng.

Quay về bộ năm người. Ta dùng tên làm ID chuỗi để dễ theo dõi. Một hệ thống thực có người trùng tên sẽ cần quy tắc ID phù hợp hơn.

### 3. Ví dụ đầu vào

Ba dòng dưới là lệnh trong ngôn ngữ khai báo của dự án. Chúng được Java truyền dưới dạng văn bản cho bộ xử lý schema.

```text
schema.propertyKey('tuổi').asInt().create();
schema.vertexLabel('người').useCustomizeStringId().properties('tuổi').create();
schema.edgeLabel('quen').link('người', 'người').create();
```

### 4. Theo dõi từng bước

| Sau lệnh | Quy tắc mới biết | Số đỉnh và cạnh thực |
|---|---|---|
| 1 | Thuộc tính tuổi có kiểu số nguyên | 0 và 0 |
| 2 | Người dùng ID chuỗi do bên gọi chọn và có thuộc tính tuổi | 0 và 0 |
| 3 | Cạnh quen đi từ một người tới một người | 0 và 0 |
| Thêm An và Bình bằng hai lần addVertex hợp lệ | Có hai đối tượng mang tuổi 20 | 2 và 0 |
| Thêm cạnh An → Bình | Hai đầu đã tồn tại và đúng nhãn | 2 và 1 |

So ba vị trí trong `edit.addVertex("người", "An", Map.of("tuổi", 20))`. Đối số đầu chọn luật, đối số thứ hai cho biết ai, đối số cuối chứa thuộc tính cụ thể. Bước khai báo nhãn chưa thực thi câu lệnh thêm người này.

### 5. Đối chiếu mã nguồn

Mở [`AlgorithmApiTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L39). Test có thêm `nullableKeys('tuổi')` để cho phép thiếu tuổi. Cho phép vắng một thuộc tính và cho phép một chuỗi bất kỳ ở chỗ số nguyên là hai quy tắc khác nhau. Theo [`SchemaScript`](../graph-server/src/main/java/vn/graphplatform/schema/script/SchemaScript.java) để biết ai đọc văn bản. Đến [`requireEnds`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) để xem vì sao tạo cạnh cần tra đỉnh.

Trong [bài nhập file](#du-lieu), giá trị mã được dùng trong cách tạo khóa của schema khác. Vì thế ID xuất ra có thể là `1:An`. Trong bài này ID tùy chọn là `An`.

### 6. Tự làm và kiểm tra

Sau khi mới chạy ba dòng khai báo và thêm riêng An, bạn thử nối An → Bình. Thiếu gì? Tạo lại nhãn người có giải quyết được không?

**Lời giải**

Thiếu chính đỉnh có ID Bình. Nhãn đã tồn tại và chỉ quy định hình dạng dữ liệu. Cần thêm Bình với thông tin hợp lệ, sau đó mới tạo cạnh. Nếu vẫn lỗi, kiểm tra kiểu ID, hướng liên kết, nhãn và khả năng nhìn thấy hai đầu.

[↑ Mục lục](#muc-luc) · [Đọc sâu 14 · Mô hình property graph, schema và danh tính đỉnh cạnh](#sau-14) · [Bài 15 →](#store)

---

<a id="store"></a>

## Bài 15 · Một cạnh được ghi ở đâu để đọc nhanh từ cả hai phía?

### 1. Bài toán

Với An → Bình, ta có hai câu hỏi thường gặp. An quen ai? Ai quen Bình? Nếu tất cả khóa chỉ bắt đầu bằng tên nguồn, câu thứ hai sẽ phải tìm ở những chỗ nào?

### 2. Khái niệm cần biết

**Kho khóa–giá trị** lưu các cặp gồm khóa nhận diện và nội dung. Trong RocksDB, khóa là dãy byte có thứ tự. Những khóa có cùng phần đầu nằm gần nhau theo thứ tự đó. **Column family** là một không gian khóa riêng trong cùng kho. Trong mã, [`Table`](../graph-server/src/main/java/vn/graphplatform/store/model/Table.java) đặt tên cho những nhóm khóa dự án dùng.

Muốn tra từ cả hai đầu, dự án sinh hai khóa cho cùng một cạnh. OUT bắt đầu từ nguồn. IN bắt đầu từ đích. Cái giá của lần đọc thuận tiện hơn là phải cập nhật nhiều dòng mỗi lần ghi.

### 3. Ví dụ đầu vào

Dùng ví dụ hai đỉnh, một cạnh của bài 14. Không có chỉ mục thuộc tính, hạn sử dụng hay kết quả thuật toán. Bảng sau viết khóa dạng dễ đọc. Bài 16 sẽ thay bằng byte thật.

| Nhóm khóa | Khóa minh họa | Nội dung để làm gì |
|---|---|---|
| VERTEX | An, Bình | Tìm hai người theo ID |
| OUT | An → quen → Bình | Từ An tìm cạnh đi |
| IN | Bình ← quen ← An | Từ Bình tìm cạnh đến |
| LABEL | người + An, người + Bình, quen + khóa cạnh | Liệt kê phần tử của một loại |

### 4. Theo dõi từng bước

1. Ghi An. Tạo một dòng VERTEX và một dòng LABEL. Tổng đang là 2.
2. Ghi Bình. Thêm hai dòng như trên. Tổng lên 4.
3. Ghi An → Bình. Sinh một OUT, một IN và một LABEL cho cạnh. Tổng lên **7 cặp khóa–giá trị**.
4. Hỏi “ai quen Bình” bằng cách đọc nhóm IN có phần đầu là Bình. Giải mã nhận nguồn An. Không cần duyệt tất cả nguồn trong OUT.
5. Xóa cạnh thì cả ba dòng liên quan tới cạnh cần được bỏ. Hai đỉnh vẫn tồn tại, còn bốn dòng.

Nếu đếm OUT lẫn IN như hai quan hệ riêng, ta đã đếm một cạnh hai lần. Số cặp khóa logic cũng không cho biết kích thước file trên đĩa.

### 5. Đối chiếu mã nguồn

Đọc [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) và chỉ nhìn `switch`. Nhánh Vertex gọi put một lần, nhánh Edge gọi hai lần. Sau switch có một lần put LABEL dùng cho cả hai. Hãy đếm các câu lệnh đó trước khi xem nhánh EXPIRY và INDEX. [`replace`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) dùng các dòng này khi cập nhật.

Cách chia nhóm khóa là quyết định của dự án. Phần sắp khóa, ghi nhật ký và đọc file là dịch vụ của RocksDB. [Phần lưu trữ chuyên sâu](#sau-15) chỉ rõ ranh giới giữa hai bên.

### 6. Tự làm và kiểm tra

Đổi sang năm đỉnh, bốn cạnh trong bài 1. Tổng có bao nhiêu cặp khóa theo cùng giả thiết? Nếu thêm riêng một đỉnh cô lập nữa thì sao?

**Lời giải**

Năm đỉnh sinh 5 × 2 = 10 dòng. Bốn cạnh sinh 4 × 3 = 12 dòng. Tổng 22, gồm 5 VERTEX, 4 OUT, 4 IN và 9 LABEL. Thêm đỉnh cô lập sinh một VERTEX và một LABEL, lên 24. Không tạo thêm OUT hoặc IN.

[↑ Mục lục](#muc-luc) · [Đọc sâu 15 · Bên trong store, từ Java đến RocksDB và ổ đĩa](#sau-15) · [Bài 16 →](#byte)

---

<a id="byte"></a>

## Bài 16 · Đọc khóa 08 41 6e 00 và tìm mọi cạnh đi từ An

### 1. Bài toán

Ở bài 15, ta nói “khóa bắt đầu bằng An”. Ổ đĩa chỉ có dãy byte. Làm sao biết tên An bắt đầu từ đâu, kết thúc ở đâu và tránh lấy nhầm các cạnh của người tên Anh?

### 2. Khái niệm cần biết

Một **byte** có 8 bit, viết gọn bằng hai chữ số hệ 16, gọi là hex. Ví dụ, `41` trong hệ 16 là 4 × 16 + 1 = 65 trong hệ 10. UTF-8 mã hóa chữ A thành byte đó. `00` là một byte có giá trị 0.

**Mã hóa** biến dữ liệu có kiểu thành byte theo quy ước. **Giải mã** làm chiều ngược lại. **Prefix** là một đoạn đầu của dãy byte. Tìm theo prefix nghĩa là giữ mọi khóa bắt đầu bằng trọn đoạn ấy.

### 3. Ví dụ đầu vào

Giả sử loại cha và loại cạnh cùng có số hiệu 1, cạnh không có trường sắp xếp bổ sung. Đây là cách chia khóa OUT của cạnh An → Bình thành các trường để đọc.

```text
08 41 6e 00   00 00 00 01   00 00 00 01   08 42 c3 ac 6e 68 00
└── An ───┘   └─ cha 1 ──┘   └─ loại 1 ─┘   └────── Bình ──────┘
```

### 4. Theo dõi từng bước

1. Đọc `08`. [`ByteWriter`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L15) quy định đây là dấu cho kiểu văn bản. Nó thuộc định dạng của kho.
2. Đọc `41 6e`. Hai byte UTF-8 lần lượt là A và n. Tiếp theo `00` kết thúc chuỗi ở ví dụ này. Đã tiêu thụ bốn byte.
3. Đọc đúng bốn byte cho số hiệu cha và bốn byte cho số hiệu loại. Ở hai vị trí này không đọc dấu kiểu 08. Ta biết trước trường tiếp theo là số do quy ước của khóa cạnh.
4. Đọc ID đích. `08` báo chuỗi, `42` là B, `c3 ac` cùng biểu diễn chữ ì, `6e 68` là nh. Cuối cùng `00`. Cả khóa dài 4 + 4 + 4 + 7 = **19 byte**.
5. Khi quét OUT theo An, dùng cả `08 41 6e 00`. ID Anh bắt đầu bằng `08 41 6e 68`. Khác ngay byte thứ tư nên bị loại.

Dấu cách trong hình để ta đọc. Trường hợp chính chuỗi chứa ký tự có mã 0 dùng quy tắc escape, được giải thích ở phần đọc sâu.

### 5. Đối chiếu mã nguồn

Theo [`vertexKey`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java#L35) → [`value`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L54) → [`text`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L97). Dừng ở nhánh String và xem mảng UTF-8 của An trước khi ghi dấu kết thúc. Sang [`edgeKey`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java#L181) để thấy thứ tự ghép. [ByteLabTest](#sau-16) có kết quả hex cố định để bạn tự so từng byte.

### 6. Tự làm và kiểm tra

Nếu quét chỉ ba byte `08 41 6e` thì điều gì xảy ra? Để tìm mọi người trỏ tới Bình nên quét bảng nào và dùng đoạn đầu nào?

**Lời giải**

Ba byte có thể nhận cả An, Anh và các tên cùng phần đầu đó. Muốn tìm người trỏ tới Bình thì quét bảng IN với `08 42 c3 ac 6e 68 00`. Bảng IN đặt ID đích ở đầu khóa, nên kết quả có thể tìm bằng một khoảng liên tục.

[↑ Mục lục](#muc-luc) · [Đọc sâu 16 · Đọc một khóa hex và tự giải mã cạnh An → Bình](#sau-16) · [Bài 17 →](#chi-muc)

---

<a id="chi-muc"></a>

## Bài 17 · Sửa tuổi An từ 20 lên 21, cần thay đổi những khóa nào?

### 1. Bài toán

Bây giờ tạo thêm một chỉ mục theo tuổi để hỏi “ai từ 20 đến dưới 22 tuổi?”. Nếu chỉ sửa nội dung đỉnh An, vì sao tìm đúng ID và tìm theo tuổi có thể cho kết quả khác nhau?

### 2. Khái niệm cần biết

**Chỉ mục** là dữ liệu phụ sắp theo tiêu chí hay tìm. Bản chính giúp đi từ ID tới tuổi. Chỉ mục tuổi giúp đi ngược từ tuổi tới danh sách ID ứng viên. Với nhiều người cùng tuổi, phải có thêm ID để khóa của họ không trùng nhau.

Ta ký hiệu `P(20)` là phần đầu của khóa chỉ mục gồm mã chỉ mục và tuổi 20. `K(An)` là khóa ID ở bài 16. `P(20) + K(An)` ở đây nghĩa là ghép byte.

### 3. Ví dụ đầu vào

Ví dụ rút gọn có An 20, Bình 20, Chi 22. Chỉ mục RANGE số 7 đã xây xong. Đây là biến thể riêng của bài tập.

```text
Bản chính                    INDEX, viết thành các trường có nghĩa
K(An)   → tuổi 20            P(20) + K(An)
K(Bình) → tuổi 20            P(20) + K(Bình)
K(Chi)  → tuổi 22            P(22) + K(Chi)
```

### 4. Theo dõi từng bước

| Khi yêu cầu sửa An tới | Trạng thái cần đạt sau khi chốt |
|---|---|
| Xác định đối tượng theo ID | K(An) không đổi |
| So nội dung cũ với mới | Bản chính có tuổi 21 |
| So hai tập khóa chỉ mục | Bỏ P(20) + K(An), thêm P(21) + K(An) |
| Kiểm tra phần còn lại | Giữ khóa tuổi của Bình, Chi và nhãn người của An |

Tìm tuổi đúng 20 sau khi sửa chỉ còn Bình. Với điều kiện `20 ≤ tuổi < 22`, bắt đầu ở P(20), gặp Bình rồi An, dừng **trước** P(22). Truy vấn trả cùng hai người dù An vừa chuyển nhóm. Nếu chỉ thử khoảng rộng này, lỗi chỉ mục cũ có thể bị che mất. Phải thử riêng tuổi 20 và 21.

### 5. Đối chiếu mã nguồn

Đặt điểm dừng ở [`replace`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java). Xem hai tập dòng sinh bởi [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java). Sau đó sang `between` (bản cũ, `element/storage/Plan.java#L107`). GTE lấy ngay phần đầu của cận dưới, LT dừng trước phần đầu của cận trên.

`Plan.of` (bản cũ, `element/storage/Plan.java#L53`) chỉ chọn chỉ mục ở trạng thái CREATED. Khi vừa xây được một phần mà đã đem tra cứu, các bản ghi chưa tới lượt lập chỉ mục có thể bị bỏ sót.

### 6. Tự làm và kiểm tra

Nếu điều kiện đổi thành `20 ≤ tuổi ≤ 22` thì có thêm ai? Tại sao không dừng ngay tại P(22)?

**Lời giải**

Có thêm Chi. Các khóa đầy đủ còn chứa ID nối sau P(22), nên dừng trước P(22) sẽ bỏ cả nhóm 22. Dùng `StoreReader.after(P(22))` làm cận trên loại trừ để đọc trọn nhóm đó. Khi có nhiều người cùng 22, tất cả đều được xét.

[↑ Mục lục](#muc-luc) · [Đọc sâu 17 · Tự thiết kế chỉ mục, chọn khoảng quét và xây lại khi đang ghi](#sau-17) · [Bài 18 →](#giao-dich-kho)

---

<a id="giao-dich-kho"></a>

## Bài 18 · Một người vừa ghi tuổi 21, vì sao người khác vẫn đọc 20?

### 1. Bài toán

Phiên đọc R đang xem báo cáo và đã đọc tuổi của An. Phiên ghi W sửa rồi chốt thành công. Nếu R đọc An lần nữa, báo cáo nên dùng tuổi nào để giữ cùng thời điểm?

### 2. Khái niệm cần biết

**Snapshot** là góc nhìn tại một thời điểm. Các lần đọc qua cùng snapshot dùng chung mốc ấy. **Khóa** điều phối những bên có thể sửa cùng một tài nguyên. **Giao dịch ghi** gom thay đổi để quyết định giữ hay hủy. Ba cơ chế này trả lời ba câu hỏi khác nhau, lần lượt là đọc phiên bản nào, ai được sửa và những thay đổi nào đi cùng nhau.

Bài 12 dùng giao dịch SQL cho vai trò. Tuổi trong bài này nằm ở kho đồ thị RocksDB, có giao dịch riêng.

### 3. Ví dụ đầu vào

Ban đầu An 20. W sẽ sửa sang 21 như bài 17. R1 là phiên đọc mở trước khi sửa. R2 là phiên đọc mới sau khi W đã commit. Không có lần sửa nào khác.

### 4. Theo dõi từng bước

| Thời điểm | Việc đang diễn ra | Giá trị có thể kiểm tra |
|---|---|---|
| t0 | R1 mở snapshot và đọc An | 20 |
| t1 | W ghi dữ liệu và chỉ mục, chưa commit | R1 vẫn thấy 20 |
| t2 | W commit thành công | Giá trị mới đã được chốt trong kho |
| t3 | R1 đọc lại trong cùng snapshot | Vẫn 20 |
| t4 | Đóng R1, mở R2, đọc An | 21 |

Vậy 20 ở t3 chưa phải dấu hiệu cache hỏng. Cần biết người đọc đang giữ mốc nào. Phải đóng snapshot đúng hạn để kho có thể giải phóng tài nguyên không còn cần thiết.

### 5. Đối chiếu mã nguồn

Xem [`aReaderKeepsSeeingTheSameMoment`](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java#L155). Test thật dùng các khóa a và b thay cho tuổi. Tự tìm lệnh ghi b nằm **bên trong** thời gian sử dụng reader cũ. Tiếp theo đọc [`read`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L61) và [`SnapshotReader`](../graph-server/src/main/java/vn/graphplatform/store/session/SnapshotReader.java). Tìm chỗ lấy và trả snapshot.

Khi debug, so ở hai lần gọi read khác nhau. Đọc lại hai lần trong một callback sẽ không kiểm tra được R2. [Phần phục hồi](#sau-18) mở rộng sang trường hợp tiến trình dừng giữa lúc chốt nhiều phần.

### 6. Tự làm và kiểm tra

W chưa commit mà gặp lỗi rồi rollback. Khi đó R1 ở t3 và R2 ở t4 thấy bao nhiêu? Nếu W đã commit nhưng đoạn code **sau khi commit** mới ném lỗi, R2 thấy bao nhiêu?

**Lời giải**

Nếu transaction bị rollback, cả hai thấy 20. Nếu đã chốt xong rồi mới có lỗi bên ngoài, R2 vẫn thấy 21. Một thông báo lỗi ở tầng gọi không chỉ ra chính xác giao dịch đã đi tới đâu. Đó là điều ta kiểm chứng trực tiếp trong bài 19.

[↑ Mục lục](#muc-luc) · [Đọc sâu 18 · Snapshot, khóa, ghi song song, phục hồi sau sự cố và backup](#sau-18) · [Bài 19 →](#thuc-hanh)

---

<a id="thuc-hanh"></a>

## Bài 19 · Đặt lỗi đúng chỗ để kiểm tra rollback bằng Java

### 1. Bài toán

Bạn thêm người thứ sáu tên Tam vào đồ thị năm người rồi chủ động ném lỗi. Muốn chứng minh Tam chưa được lưu, cần đặt lỗi ở đâu, bắt lỗi ở đâu và đọc lại khi nào?

### 2. Khái niệm cần biết

**Callback** là phần công việc bạn chuyển cho một phương thức khác để phương thức ấy gọi vào thời điểm thích hợp. `data.write(g, edit -> { ... })` nhận một callback. Bên trong, biến `edit` cung cấp các thao tác ghi.

**Ngoại lệ** báo quá trình xử lý không hoàn tất bình thường. **Assertion** là câu kiểm tra tự động. Ở đây có hai câu hỏi tách biệt. Mã có ném đúng lỗi không? Dữ liệu sau lỗi có đúng không?

### 3. Ví dụ đầu vào

Trích từ [HanhTrinhTest hoàn chỉnh](#sau-19). Đã có năm người và bốn cạnh trước đoạn này.

```java
assertThatThrownBy(() -> data.write(g, edit -> {
    edit.addVertex("người", "Tam", Map.of("tuổi", 21));
    throw new IllegalStateException("dừng thử");
})).isInstanceOf(IllegalStateException.class).hasMessage("dừng thử");

long n = data.read(g, view -> view.vertices(Search.all()).count());
assertThat(n).isEqualTo(5);
```

### 4. Theo dõi từng bước

1. Đọc từ trong ra ngoài. `edit.addVertex` yêu cầu ghi Tam vào giao dịch đang mở.
2. `throw` chấm dứt callback trước khi nó có thể trả về bình thường. Lỗi thoát ra khỏi phạm vi công việc ghi.
3. Kho rời giao dịch chưa chốt và hủy phần ghi. Sau khi lỗi đi ra khỏi write, `assertThatThrownBy` mới kiểm tra lớp ngoại lệ và thông báo.
4. `data.read` mở một lần đọc mới. `Search.all()` chọn mọi đỉnh nhìn thấy. `count()` trả một số kiểu long. Mong đợi 5.
5. Trong phần tiếp theo của test, hai câu truy vấn độc lập cùng đếm được 4 cạnh. Việc ghi Tam thất bại không được hủy giao dịch tạo năm người đã hoàn tất trước đó.

### 5. Đối chiếu mã nguồn

Tạo file đúng package như [hướng dẫn thử tích hợp](#sau-19). Trong `graph-server` chạy `mvn "-Dtest=HanhTrinhTest" test`. Dừng ở dòng ném lỗi và ở lần đọc lại. Lần theo [`GraphStore.write`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L69) đến [`commit`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L172). Ở nhánh lỗi này, phần ghi Tam không đi đến commit thành công.

Test chỉ đếm 5 có một giới hạn. Nếu một lỗi khác xóa An rồi thêm Tam, số lượng vẫn bằng 5. Bài nâng cao là so đúng tập năm ID.

### 6. Tự làm và kiểm tra

Giữ lần kiểm tra ngoại lệ ở ngoài, nhưng cho callback ghi Tam trả về thành công, đợi write kết thúc rồi mới ném cùng lỗi. Hai assertion nào sẽ đạt hoặc trượt?

**Lời giải**

Nếu lỗi vẫn được ném bên trong khối mà assertThatThrownBy quan sát, kiểm tra loại lỗi và thông báo vẫn đạt. Kiểm tra `n == 5` sẽ trượt vì giao dịch ghi đã commit và n bằng 6. Đây là lý do cần kiểm tra lại trạng thái, kể cả khi đã nhận đúng ngoại lệ.

[↑ Mục lục](#muc-luc) · [Đọc sâu 19 · Thực hành tích hợp từ Spring bean tới cạnh vật lý và truy vấn](#sau-19) · [Bài 20 →](#truy-van)

---

<a id="truy-van"></a>

## Bài 20 · Hai câu truy vấn khác nhau cùng đếm bốn cạnh như thế nào?

### 1. Bài toán

Bài 15 có 4 dòng OUT và 4 dòng IN. Vì sao hai câu truy vấn của bài 19 đều trả 4? Ta sẽ tự lập bảng kết quả trước khi đọc bộ máy truy vấn.

### 2. Khái niệm cần biết

**Cypher** cho phép mô tả hình dạng cần tìm. Một **mẫu** gồm các biến đặt tên cho phần khớp dữ liệu. **Gremlin** diễn đạt phép duyệt bằng chuỗi bước. Cả hai sử dụng mô hình đỉnh và cạnh của dự án.

**Bộ phân tích cú pháp** biến chữ thành các thành phần mà chương trình hiểu. **Kế hoạch** chọn thứ tự tìm dữ liệu. **Thực thi** tạo các kết quả cụ thể. Hiểu ba khâu này giúp phân biệt viết sai câu, chọn cách tìm tốn kém và nhận sai kết quả.

### 3. Ví dụ đầu vào

```cypher
MATCH (a)-[r]->(b) RETURN count(r)
```

Đọc thành “tìm những bộ gồm đỉnh a, cạnh r đi ra từ a và đỉnh b mà r trỏ tới, sau đó đếm r”. Chữ a là tên biến, không phải người có ID a.

```text
g.E().count()
```

Đọc thành “từ nguồn duyệt g, lấy các cạnh E rồi đếm các phần tử”.

### 4. Theo dõi từng bước

| a | r biểu diễn quan hệ | b | Đếm cộng dồn |
|---|---|---|---:|
| An | An → Bình | Bình | 1 |
| Bình | Bình → Chi | Chi | 2 |
| Chi | Chi → An | An | 3 |
| Dung | Dung → An | An | 4 |

Em không khớp với một cạnh. An xuất hiện hai lần ở cột b. Nếu đổi câu hỏi thành số người đích **khác nhau**, đáp án là 3. OUT và IN là hai cách tìm lại cùng một quan hệ. Bảng mô tả ý nghĩa của câu truy vấn, động cơ có thể dùng đường đếm nhanh hơn khi đủ điều kiện.

### 5. Đối chiếu mã nguồn

Ở [HanhTrinhTest](#sau-19), đặt điểm dừng tại `queries.readRows`. Đi vào [`QueryEngines`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryEngines.java), xem ngôn ngữ chọn implementation nào. Nhánh Cypher đi từ [`CypherEngine`](../graph-server/src/main/java/vn/graphplatform/query/cypher/CypherEngine.java) sang [`Parser`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/CypherParser.java), [`MatchPlan`](../graph-server/src/main/java/vn/graphplatform/query/cypher/plan/MatchPlan.java) và [`Interpreter`](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/Interpreter.java). Nhánh Gremlin dùng [`GremlinEngine`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinEngine.java) và [`SearchStrategy`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/SearchStrategy.java). Cả hai đưa giá trị ra [`Rows`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java).

Đọc `rows().getFirst().getFirst()` từ trái sang phải. Lấy các hàng, chọn hàng đầu, chọn ô đầu. Đếm bốn cạnh cho **một hàng chứa số 4**.

### 6. Tự làm và kiểm tra

Nếu kiểm tra `rows().size()` trên câu Cypher ở trên, kết quả dự kiến là 1 hay 4? Nếu xóa Dung → An rồi đếm lại, đổi giá trị nào?

**Lời giải**

Số hàng vẫn là 1 vì phép tổng hợp trả một kết quả chung. Trước khi xóa, ô đầu là 4. Sau khi xóa còn 3 cạnh nên ô đầu là 3. Cần phân biệt kích thước bảng kết quả với giá trị trong bảng.

[↑ Mục lục](#muc-luc) · [Đọc sâu 20 · Bên trong Cypher và Gremlin, từ cú pháp tới kế hoạch thực thi](#sau-20) · [Bài 21 →](#tac-vu)

---

<a id="tac-vu"></a>

## Bài 21 · Điều gì xảy ra giữa lúc nhận mã tác vụ và lúc có kết quả?

### 1. Bài toán

Giả sử bấm tính PageRank, trình duyệt nhận được số 42. Đây có phải số điểm của An? Nếu vừa hủy tác vụ mà luồng tính vẫn còn chạy, chỗ nào cần kiểm tra?

### 2. Khái niệm cần biết

**Tác vụ nền** là công việc có thể tiếp tục sau khi yêu cầu gửi việc đã nhận phản hồi. **Mã tác vụ** dùng tra lại đúng lần chạy. **Worker** là luồng làm công việc. Bảng SQL ghi trạng thái. **Handler** là phần mã biết việc cụ thể cần làm.

Hãy tách ba câu hỏi. Máy chủ đã nhận việc chưa? Worker đang làm tới đâu? Dữ liệu kết quả đã hoàn chỉnh và đọc được chưa?

### 3. Ví dụ đầu vào

Giả sử 42 là ID minh họa. Dưới đây là hai API khác nhau, không trộn tên đường dẫn hoặc tên trường giữa hai hàng.

| Ví dụ | Gửi việc sau phần địa chỉ đồ thị | Dùng mã nhận được để xem |
|---|---|---|
| [API chính](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java) | `POST .../algorithms/olap/pagerank` | `GET .../algorithms/olap/42`, xem `data.status` |
| API tương thích (bản cũ, `compat/QueriesTest.java#L96`) | `POST .../jobs/algorithm/page_rank` | `GET .../tasks/42`, xem `task_status` |

Ở dòng thứ hai, test dùng đồ thị riêng a, b, c, d. Ta mượn test để theo giao thức, không dùng điểm của bốn đỉnh đó cho bài tính tay năm người.

### 4. Theo dõi từng bước

1. [`add`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java#L66) lưu việc ở trạng thái NEW và phát sự kiện. ID có thể được trả về trước khi có điểm số.
2. Khi được chọn, [`start`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java#L63) chỉ đổi dòng còn NEW sang RUNNING. Hai bên cùng muốn chạy, chỉ bên cập nhật được một dòng mới giành việc.
3. Phần xử lý thuật toán tính và lưu kết quả. `Results` (bản cũ, `element/Results.java#L73`) ghi `rows = -1` khi chưa hoàn tất, sau đó ghi số hàng thật. Với ví dụ PageRank năm người và đủ quyền, số hàng cuối là 5.
4. Khi thành công, trạng thái thành SUCCESS. `TasksApi` (bản cũ, `compat/task/TasksApi.java#L139`) đổi tên trạng thái thành chữ thường `success` cho API tương thích. Tại thời điểm hỏi lần đầu, có thể công việc đã xong nên không nhất thiết quan sát đủ mọi trạng thái.

### 5. Đối chiếu mã nguồn

Mở [`package-info`](../graph-server/src/main/java/vn/graphplatform/task/package-info.java). Module task chỉ khai báo phụ thuộc vào graph, auth và common. Nó quản lý **khi nào chạy** và **trạng thái chạy**. Thuật toán cụ thể thuộc module algorithm. `TasksApi` (bản cũ, `compat/task/TasksApi.java#L21`) thuộc compat, có thể dùng cả TaskService và AlgorithmService để trình bày kết quả.

Chạy `mvn "-Dtest=QueriesTest#jobs" test`. Dừng tại `tasks.get` (bản cũ, `compat/task/TasksApi.java#L86`). Xem ID được trả và Task đọc lại. Lặp thao tác này với [`finish`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java#L79) để biết điều kiện cập nhật cuối cùng.

### 6. Tự làm và kiểm tra

SQL đã đổi trạng thái 42 sang CANCELLED. Worker về muộn, thực hiện `finish` chỉ cập nhật dòng RUNNING. Số dòng thay đổi là bao nhiêu? Điều đó chứng minh worker đã giải phóng mọi thứ chưa?

**Lời giải**

Không dòng nào còn thỏa điều kiện nên số dòng thay đổi là 0. Trạng thái hủy được giữ. Muốn biết worker đã thoát và đóng reader chưa, cần quan sát việc đang chạy và vòng đời tài nguyên riêng. [Bài điều tra JVM](#sau-29) cho ví dụ thực tế.

[↑ Mục lục](#muc-luc) · [Đọc sâu 21 · Tác vụ nền, hủy việc, chạy lại và cách lưu kết quả OLAP](#sau-21) · [Bài 22 →](#da-luong)

---

<a id="da-luong"></a>

## Bài 22 · Biến danh sách hàng xóm thành hai mảng số trong RAM

### 1. Bài toán

Ở bài 3 ta phải quét cả bốn đích để đếm cạnh tới An. Khi thuật toán cần hỏi hàng nghìn lần, có cách nào biết ngay đoạn nào chứa những người trỏ tới An?

### 2. Khái niệm cần biết

Đánh số liên tục cho mỗi người để dùng làm vị trí mảng. **CSR** là cách nối các danh sách hàng xóm thành một mảng dài và dùng mảng thứ hai đánh dấu ranh giới từng danh sách.

Trong [`Links`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java), `to` giữ các số hiệu hàng xóm. `start[v]` là vị trí bắt đầu đoạn của v, `start[v+1]` là vị trí đầu tiên **sau** đoạn đó. Ta đọc từ mốc trái tới trước mốc phải. Hiệu hai mốc cho số phần tử.

### 3. Ví dụ đầu vào

Đặt An = 0, Bình = 1, Chi = 2, Dung = 3, Em = 4. Ở đây ta dựng chiều **đi vào**. Hãy đọc từ cột giữa sang cột phải.

| Người được hỏi | Ai trỏ tới? | Số hiệu cần nối |
|---|---|---|
| An | Chi, Dung | 2, 3 |
| Bình | An | 0 |
| Chi | Bình | 1 |
| Dung | Không ai | Rỗng |
| Em | Không ai | Rỗng |

### 4. Theo dõi từng bước

```text
độ dài mỗi hàng       2  1  1  0  0
start              [0, 2, 3, 4, 4, 4]
to                 [2, 3, 0, 1]
vị trí trong to     0  1  2  3
```

1. Viết số 0 đầu mảng start rồi lần lượt cộng độ dài mỗi hàng. Thêm 2 được 2, thêm 1 được 3, thêm 1 được 4, sau đó cộng hai số 0.
2. Với An, lấy start[0] và start[1] được 0, 2. Đọc to ở vị trí 0 và 1. Hai giá trị 2 và 3 là **ID đã đánh số** của Chi và Dung.
3. Với Bình, hai mốc 2 và 3 cho đúng một vị trí là 2. `to[2] = 0` nên An trỏ tới Bình.
4. Dung và Em đều có hai mốc bằng nhau. Không cần tạo danh sách riêng cho hai hàng rỗng. Mốc thứ sáu là điểm dừng của người cuối cùng.

### 5. Đối chiếu mã nguồn

Mở [`Links.of`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java#L15), theo dõi lúc đếm vào ô kế tiếp, cộng dồn, sao chép start sang next rồi điền to. Tiếp theo mở [`Job.read`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L106). `ids` dùng đổi số về tên, `numbers` dùng đổi tên sang số. So theo tên khi chạy thật vì thứ tự đọc thực tế có thể khác quy ước trên giấy.

Đối chiếu bài 15. Khóa IN giúp tìm từ kho. Mảng IN ở đây là bản dữ liệu tạm trong bộ nhớ để tính nhiều vòng.

### 6. Tự làm và kiểm tra

Nếu chỉ có ba mốc đầu của start là 0, 2, 3 thì biết ngay những gì về An và Bình mà không cần xem to? Không biết những gì?

**Lời giải**

Biết An có 2 cạnh vào, Bình có 1, vì lấy 2 − 0 và 3 − 2. Chưa biết ai trỏ tới họ. Cần mảng to để biết số hiệu và mảng ids để đổi số hiệu về tên.

[↑ Mục lục](#muc-luc) · [Đọc sâu 22 · Nạp mạng vào RAM, mảng CSR, phân việc và dự trù bộ nhớ](#sau-22) · [Bài 23 →](#duong-di)

---

<a id="duong-di"></a>

## Bài 23 · Tự tìm đường bằng BFS và giải thích vì sao đường đó ngắn nhất

### 1. Bài toán

Hình ở bài 1 chỉ có một lựa chọn tại mỗi bước. Bây giờ thêm riêng cạnh Dung → Bình. Có hai đường từ Dung đến Chi. Nếu duyệt nhánh An trước, làm sao vẫn tìm ra đường ngắn hơn?

### 2. Khái niệm cần biết

**BFS** là tìm kiếm theo chiều rộng. Nó xét những điểm cách nguồn một cạnh trước khi đi sâu thêm một tầng. Dùng **hàng đợi** theo nguyên tắc vào trước ra trước để giữ thứ tự đó.

Dùng thêm bảng `truoc`. Khi gặp v lần đầu từ u, lưu `truoc[v] = u`. Bảng này vừa đánh dấu đã gặp, vừa lưu thông tin để dựng đường ngược từ đích.

### 3. Ví dụ đầu vào

Trong ví dụ mới, duyệt hàng xóm của Dung theo thứ tự An rồi Bình. Trích hai lệnh trong [TimDuong.java](#sau-23).

```java
String u = doi.removeFirst();
for (String v : di.getOrDefault(u, List.of())) {
    if (truoc.putIfAbsent(v, u) == null) doi.addLast(v);
}
```

`removeFirst` lấy người ở đầu. `putIfAbsent` chỉ ghi nếu chưa có giá trị. Ở bài này mọi cha đã ghi đều khác null, nên trả null cho biết vừa ghi cha lần đầu. `addLast` đưa người mới vào cuối.

### 4. Theo dõi từng bước

| Người vừa lấy | Xét các cạnh đi | Hàng đợi sau lượt này | Cha mới |
|---|---|---|---|
| Khởi tạo | Đánh dấu nguồn | Dung | Dung ← Dung |
| Dung | Tới An và Bình | An, Bình | An ← Dung, Bình ← Dung |
| An | Tới Bình, đã gặp | Bình | Không ghi đè |
| Bình | Tới Chi | Chi | Chi ← Bình |
| Chi | Chạm đích | Rỗng | Dừng |

Lần ngược Chi ← Bình ← Dung rồi đảo danh sách. Kết quả **Dung → Bình → Chi**, dài 2 cạnh. Nếu An ghi đè cha của Bình thì lại nhận đường dài 3.

Vì sao lần gặp đầu có thể tin được? Nếu có đường chỉ mất một bước tới Chi, Chi đã được phát hiện khi lấy Dung. Tổng quát hơn, trước khi lấy một đỉnh của tầng k + 1, hàng đợi đã cho ta xử lý hết tầng k. Lập luận này dùng giả thiết mọi bước đều tính một đơn vị.

### 5. Đối chiếu mã nguồn

[TimDuong.java](#sau-23) dùng bốn cạnh gốc. Chạy bản gốc trước, dự đoán ba bước. Sau đó thêm `new BuoiDau.Canh("Dung", "Bình")` vào cuối danh sách đầu vào và chạy lại. [`ShortestPaths`](../graph-server/src/main/java/vn/graphplatform/execution/traversal/ShortestPaths.java) trong dự án mở rộng từ hai phía. Tìm `start.front`, `end.front` và điều kiện chọn bên có ít đỉnh hơn.

Nếu mỗi cạnh có chi phí khác nhau, xem [Dijkstra](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java). Hàng đợi ưu tiên lấy tổng chi phí nhỏ nhất đang biết. Không thể áp dụng quy tắc chốt ngay lúc gặp đỉnh lần đầu của BFS.

### 6. Tự làm và kiểm tra

Giả sử cạnh mới Dung → Bình giá 10, ba cạnh Dung → An, An → Bình, Bình → Chi mỗi cạnh giá 1. Đường ít bước nhất và đường rẻ nhất có giống nhau không?

**Lời giải**

Ít bước nhất là Dung → Bình → Chi, hai bước nhưng giá 11. Rẻ nhất là Dung → An → Bình → Chi, ba bước giá 3. Cần hỏi “ngắn theo đại lượng nào” trước khi chọn thuật toán. Các cạnh có giá không âm nên có thể dùng Dijkstra cho bài tính chi phí.

[↑ Mục lục](#muc-luc) · [Đọc sâu 23 · BFS, BFS hai đầu, Dijkstra và cách dựng lại đường đi](#sau-23) · [Bài 24 →](#pagerank)

---

<a id="pagerank"></a>

## Bài 24 · Tự tính vì sao An nhận 0,404 điểm PageRank ở vòng đầu

### 1. Bài toán

Quay về đúng bốn cạnh gốc, bỏ nhánh bổ sung ở bài 23. Ta có tổng cộng 1 điểm chia cho năm người. Sau một lượt lan điểm, An nhận bao nhiêu? Nếu quên Em thì tổng điểm thất thoát ở đâu?

### 2. Khái niệm cần biết

**PageRank** mô tả xác suất đang ở mỗi đỉnh khi liên tục chọn đi theo cạnh hoặc bắt đầu lại. Ban đầu mỗi người giữ 1/5 = 0,2. Đặt xác suất đi tiếp bằng 0,85, nên phần bắt đầu lại là 0,15. Trong bản PageRank toàn mạng, phần bắt đầu lại chia đều cho năm người.

Nếu có nhiều lối ra, người đó chia phần đi tiếp cho các cạnh đi ra. Em không có lối ra, nên phần lẽ ra đi tiếp của Em cũng phải được chia lại. Mỗi vòng đọc điểm cũ để tính trọn bảng điểm mới.

### 3. Ví dụ đầu vào

Tính một người trước. Hai người trỏ tới An là Chi và Dung. Mỗi người chỉ có một cạnh đi ra nên đóng góp `0,85 × 0,2 = 0,17` cho An.

| Nguồn điểm của An | Cách tính | Số điểm |
|---|---|---:|
| Nhận từ Chi | 0,85 × 0,2 | 0,17 |
| Nhận từ Dung | 0,85 × 0,2 | 0,17 |
| Phần bắt đầu lại của cả mạng | 0,15 / 5 | 0,03 |
| Phần đi tiếp bị kẹt ở Em | 0,85 × 0,2 / 5 | 0,034 |

### 4. Theo dõi từng bước

1. Cộng hai khoản cuối, mọi người đều nhận phần cơ sở 0,064.
2. An có 0,17 + 0,17 + 0,064 = **0,404**. Bình chỉ nhận từ An, Chi chỉ nhận từ Bình nên mỗi người có 0,234. Dung và Em không ai trỏ tới, mỗi người có 0,064.
3. Kiểm tra tổng 0,404 + 0,234 + 0,234 + 0,064 + 0,064 = 1. Nếu bỏ khoản 0,034 cho mỗi người, tổng chỉ còn 0,83.
4. Bắt đầu vòng 2. Bây giờ Em có 0,064, phần cơ sở mới là `(0,15 + 0,85 × 0,064) / 5 = 0,04088`. Bình nhận từ An nên có `0,85 × 0,404 + 0,04088 = 0,38428`.

### 5. Đối chiếu mã nguồn

Mở [vòng lặp spread](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java). Tìm bốn tên theo thứ tự. `share` chia điểm cũ theo bậc ra, `stuck` là tổng điểm ở nơi không có đường ra, `coming` cộng phần từ hàng xóm đi vào **trước khi nhân 0,85**, `then` giữ kết quả mới. Tại An ở vòng 1, coming là 0,4 và then là 0,404.

Nếu cập nhật An ngay vào mảng cũ rồi lấy 0,404 để tính Bình **trong cùng vòng đầu**, bạn đã dùng kết quả của vòng sau quá sớm. [Bảng tính nhiều vòng](#sau-24) giúp phát hiện sai từ vòng nào.

### 6. Tự làm và kiểm tra

Dùng đúng điểm vòng 1 và phần cơ sở vòng 2. Tính điểm An ở vòng 2. Vì sao An không tiếp tục nhận đúng 0,34 qua cạnh?

**Lời giải**

An nhận từ Chi đang có 0,234 và Dung đang có 0,064. Phần chuyển theo cạnh là `0,85 × (0,234 + 0,064) = 0,2533`. Thêm 0,04088 được **0,29418**. Cạnh không đổi nhưng điểm người chuyển đã đổi.

[↑ Mục lục](#muc-luc) · [Đọc sâu 24 · Tính tay PageRank, PPR và năm phép đo độ trung tâm](#sau-24) · [Bài 25 →](#cong-dong)

---

<a id="cong-dong"></a>

## Bài 25 · Tại sao cùng một đồ thị lại có hai hoặc ba nhóm liên thông?

### 1. Bài toán

Dung có đường tới An. An có đường về Dung không? Trước khi chia nhóm, cần nói rõ nhóm có yêu cầu đi được cả hai chiều hay không.

### 2. Khái niệm cần biết

**Liên thông yếu**, viết tắt WCC, cho phép bỏ qua chiều cạnh để kiểm tra hai người có nối với nhau không. **Liên thông mạnh**, viết tắt SCC, yêu cầu có đường đi theo mũi tên từ người thứ nhất đến người thứ hai và có cả đường quay ngược lại. Hai đường có thể qua những người trung gian khác nhau.

Một đỉnh đứng riêng vẫn tạo thành một nhóm. Hai đỉnh có thể ở cùng SCC dù không có hai cạnh trực tiếp đối xứng.

### 3. Ví dụ đầu vào

Dùng lại hình ở bài 1. Thử đi theo chiều mũi tên giữa ba cặp sau.

| Cặp | Chiều thứ nhất | Chiều về |
|---|---|---|
| An, Bình | An → Bình | Bình → Chi → An |
| Dung, An | Dung → An | Không có |
| Em, An | Không có | Không có |

### 4. Theo dõi từng bước

1. Tạm che các đầu mũi tên. Nối An, Bình, Chi thành một nhóm. Dung dính với An nên vào cùng nhóm. Em đứng riêng. WCC có **2 nhóm**.
2. Khôi phục hướng. Từ An đi được tới Bình và Chi. Từ hai người đó đều về An được. Ba người ở cùng một SCC.
3. Muốn về Dung phải có ít nhất một cạnh trỏ tới Dung. Không có cạnh nào như vậy. Dung tự thành nhóm. Em cũng tự thành nhóm. SCC có **3 nhóm**.
4. So hai kết quả bằng danh sách thành viên. Số đại diện nội bộ có thể đổi khi thứ tự duyệt thay đổi.

### 5. Đối chiếu mã nguồn

[`weak`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java#L22) dùng mảng parent. Ban đầu mỗi đỉnh là một nhóm, gặp cạnh thì gộp hai nhóm. [`strong`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java#L31) dùng thuật toán Tarjan, đánh số lúc đi vào từng đỉnh và theo dõi nhóm chưa chốt. Tập trung trước vào cạnh từ Chi về An. Cạnh đó cho phép cả nhánh quay về đỉnh đã mở.

Đọc [mô phỏng các mảng order, low, open](#sau-25) khi đã tự chia đúng nhóm. [`GlobalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L52) là nơi so kết quả máy tính với quy tắc liên thông.

### 6. Tự làm và kiểm tra

Thêm cạnh Chi → Dung, giữ các cạnh còn lại. Bây giờ WCC và SCC còn mấy nhóm? Thêm riêng Em → An vào hình gốc thì sao?

**Lời giải**

Thêm Chi → Dung tạo được đường về Dung, nên bốn người liên thông mạnh, Em riêng. Cả hai phép chia có 2 nhóm. Nếu chỉ thêm Em → An vào hình gốc thì WCC còn 1 nhóm. SCC vẫn 3 nhóm vì không có đường quay lại Dung hoặc Em.

[↑ Mục lục](#muc-luc) · [Đọc sâu 25 · Thành phần liên thông, tam giác, độ tương tự và cộng đồng](#sau-25) · [Bài 26 →](#danh-muc)

---

<a id="danh-muc"></a>

## Bài 26 · Chọn thuật toán từ câu hỏi thay vì học thuộc 53 tên

### 1. Bài toán

“Đúng hai bước từ Dung” và “cách Dung không quá hai bước” có cho cùng kết quả không? Vì sao gõ đúng tên `kout` vẫn có thể gọi sai phép tính mình cần?

### 2. Khái niệm cần biết

Trong dự án, nhóm **OLTP** trả lời truy vấn quanh một số đỉnh. Nhóm **OLAP** tổ chức công việc phân tích chạy nền. Mỗi nhóm có một bảng ánh xạ từ tên sang hàm Java. **Tên nhóm và tên hàm** cùng quyết định nơi thực thi.

Trước khi so, ghi hướng đi, có lấy nguồn không, độ sâu và cách xử lý trùng. Đổi đồng thời hai điều kiện khiến ta khó biết khác biệt đến từ đâu.

### 3. Ví dụ đầu vào

Trên hình gốc, đi OUT từ Dung, xét những người **khác nguồn**. Viết mỗi người vào tầng đầu tiên gặp được.

```text
tầng 0        Dung
tầng 1        An
tầng 2        Bình
tầng 3        Chi
không tới     Em
```

### 4. Theo dõi từng bước

1. Đúng hai bước là chọn riêng tầng 2, được Bình.
2. Không quá hai bước và bỏ nguồn là lấy tầng 1 và 2, được An, Bình.
3. Nếu trả cả nguồn có khoảng cách bằng 0, cần thêm Dung. Phải đọc quy ước xuất của API trước khi so kết quả.
4. Nếu đổi chiều sang BOTH, có thể đi từ An sang Chi theo cạnh ngược. Lúc ấy tầng 2 còn có Chi. Đó là thay đổi do hướng, không liên quan đến tên thuật toán.

### 5. Đối chiếu mã nguồn

Đọc [`LocalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/engine/LocalAlgorithms.java) và [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java). Cả hai constructor nhận các nhóm bean và đưa các hàm vào Map. Ở [kout cục bộ](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/Neighborhood.java), tra ý nghĩa max_depth và nearest. Sang [kout phân tích](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/path/Distances.java), bước tối đa lấy qua job.maxStep và hướng mặc định BOTH. Muốn đối chiếu ví dụ phải đặt OUT.

[Bảng tra từng khóa và test](#sau-26) có 29 mục OLTP và 24 mục OLAP. Khi muốn hiểu một khóa, chỉ cần đi theo một hàng tới cách đọc tham số, thuật toán và test. Đừng cố ghi nhớ cả bảng trước khi chạy một ví dụ.

### 6. Tự làm và kiểm tra

Một người cần tổng chi phí nhỏ nhất từ một nguồn đến nhiều nơi, cạnh có giá khác nhau và không âm. Chọn `sssp` hay `singlesourceshortestpath` trong mã dự án này?

**Lời giải**

Chọn `singlesourceshortestpath` trong [`WeightedPaths`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) và cấu hình thuộc tính trọng số. [`sssp`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/path/Distances.java) trong repo đo theo số bước. Dùng ví dụ đường giá 11 và 3 của bài 23 làm phép thử phân biệt.

[↑ Mục lục](#muc-luc) · [Đọc sâu 26 · Tra cứu toàn bộ 53 mục đăng ký thuật toán theo mã nguồn](#sau-26) · [Bài 27 →](#tich-hop)

---

<a id="tich-hop"></a>

## Bài 27 · Kafka đã đọc bản tin 42, khởi động lại nên đọc từ đâu?

### 1. Bài toán

Bản tin 42 tạo một đỉnh. Ứng dụng vừa ghi đỉnh thì tắt trước khi kịp báo cho Kafka. Nếu đọc lại 42 có thể lặp công việc. Nếu bỏ qua 42 khi chưa ghi xong, lại mất dữ liệu. Dùng dấu mốc nào để quyết định?

### 2. Khái niệm cần biết

**Kafka** lưu bản tin theo các luồng có thứ tự gọi là partition. **Offset** là vị trí trong một partition. Đối với ví dụ này, xử lý xong bản tin 42 thì vị trí kế tiếp cần đọc là 43.

**Checkpoint** của việc nhập là thông tin lưu lại để chạy tiếp. Hãy phân biệt đã lấy bản tin vào bộ nhớ, đã ghi kết quả vào kho và đã báo vị trí cho Kafka. Ba sự kiện ấy diễn ra ở các thời điểm khác nhau.

### 3. Ví dụ đầu vào

Giả sử chỉ có một bản tin hợp lệ mới ở partition 0. Bản tin này tạo một đỉnh có ID chưa tồn tại. Partition 1 chưa làm gì.

```text
Trước khi đọc       partition 0 → 42     partition 1 → 7
Sau khi xử lý 42    partition 0 → 43     partition 1 → 7
```

Giữ cùng cấu hình nguồn và công việc có hỗ trợ đọc tiếp. Giả sử các bản tin cần đọc vẫn còn ở máy chủ Kafka.

### 4. Theo dõi từng bước

| Nếu chương trình dừng tại đây | Dữ liệu bền trong kho | Khi chạy tiếp |
|---|---|---|
| Đã lấy bản tin, chưa commit kho | Chưa có đỉnh mới, mốc 42 | Đọc từ 42 |
| Đã commit kho, chưa báo thành công cho Kafka | Có đỉnh mới, mốc 43 | Đọc từ 43 theo mốc công việc |
| Cả hai thao tác xong | Có đỉnh mới, mốc 43 | Đọc từ 43 |

Điểm quan trọng là đỉnh mới và mốc 43 được ghi trong cùng giao dịch của kho. Nếu tăng mốc trước rồi mới ghi đỉnh ở giao dịch khác, giữa hai bước có thể xuất hiện trạng thái “đã qua 42 nhưng chưa có đỉnh”. Giao dịch này không bao trùm mọi hệ thống bên ngoài.

### 5. Đối chiếu mã nguồn

Đặt ba điểm dừng theo thứ tự [ghi nhớ offset kế tiếp trong bộ nhớ](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) → [`editor.note`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java#L403) → [`commitAsync`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java). Lệnh note nằm trong callback, chỉ khi giao dịch kho chốt thành công mới có mốc đã lưu. Khi mở lại, [`seek`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) chọn chỗ bắt đầu của từng partition.

[Bảng năm kiểu nguồn](#sau-27) đặt offset cạnh số dòng file, bộ khóa SQL và ID trong đồ thị. Cùng mục tiêu tiếp tục công việc, mỗi nguồn có cách diễn tả vị trí khác nhau.

### 6. Tự làm và kiểm tra

Mốc lưu của partition 0 là 42 nhưng bản tin sớm nhất Kafka còn giữ là 45. Có thể suy ra nội dung của ba bản tin đã mất từ checkpoint không?

**Lời giải**

Không. Mốc chỉ ghi vị trí. [`KafkaSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) tạo dòng báo đoạn 42–44 đã bị xóa rồi đưa vị trí lên đầu còn đọc được. Muốn khôi phục nội dung cần một nguồn dữ liệu khác có giữ các bản tin ấy.

[↑ Mục lục](#muc-luc) · [Đọc sâu 27 · Kết nối file, JDBC, WebHDFS, đồ thị và Kafka qua một luồng ETL](#sau-27) · [Bài 28 →](#ai)

---

<a id="ai"></a>

## Bài 28 · Từ câu hỏi tiếng Việt đến đoạn tài liệu dùng để trả lời

### 1. Bài toán

Khi hỏi “Dung đến Chi qua những ai, tài liệu nào giải thích quan hệ quen?”, cần kiểm tra phần nào bằng cạnh trong đồ thị, phần nào bằng văn bản? Nếu câu trả lời sai thì bắt đầu kiểm tra từ đâu?

### 2. Khái niệm cần biết

**Truy xuất** là tìm bằng chứng liên quan. **Sinh câu trả lời** là dùng thông tin đã có để diễn đạt câu trả lời. Khi hệ thống truy xuất trước rồi đưa bằng chứng cho mô hình, cách làm này được gọi là **RAG**.

Tìm theo từ chú ý những chữ xuất hiện. Tìm theo nghĩa dùng **vector**, một dãy số do mô hình tạo để biểu diễn nội dung. Mỗi cách có thể cho một thứ tự khác. Dự án dùng **RRF**, tức kết hợp theo thứ hạng trong từng danh sách.

### 3. Ví dụ đầu vào

Giả sử sau khi kiểm tra quyền, có ba đoạn tài liệu X, Y, Z. Tìm theo từ cho X đứng đầu, Y thứ hai. Tìm theo nghĩa cho Y đứng đầu, Z thứ hai. Đây là kết quả giả định để tính thuật toán, không phải câu trả lời của mô hình thật.

```text
theo từ       1. X      2. Y
theo nghĩa    1. Y      2. Z
```

### 4. Theo dõi từng bước

1. Hạng 1 được `1 / (60 + 1)`, khoảng 0,016393. Hạng 2 được `1 / (60 + 2)`, khoảng 0,016129. Đoạn không xuất hiện ở nhánh đó nhận 0 từ nhánh đó.
2. X được 0,016393. Y đứng ở cả hai danh sách nên được 0,016129 + 0,016393 ≈ **0,032522**. Z được 0,016129.
3. Thứ tự chung là Y, X, Z. Nếu chỉ lấy một đoạn, hệ thống chọn Y. Được xếp đầu chưa bảo đảm Y chứa câu trả lời đúng. Hãy đọc nội dung thật của Y.
4. Với phần đường đi, so kết quả truy vấn đồ thị với Dung → An → Bình → Chi. Nếu nguồn chỉ chứa hai tên mà thiếu một cạnh, chưa đủ chứng cứ cho cả con đường.

### 5. Đối chiếu mã nguồn

Tại [`search`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentSearch.java#L44), xem `words` và `meaning`. Bước qua [`fuse`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentSearch.java#L78), xem Map điểm theo ID đoạn. Trong [`AnswerService`](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java), phân biệt danh sách nguồn được chọn với nội dung cuối gửi dần cho người dùng. Khi thiếu chứng cứ, lần lượt kiểm tra quyền, kết quả từng nhánh, danh sách sau khi trộn rồi mới xem câu trả lời.

[Phần chuyên sâu](#sau-28) giải thích đường từ PDF tới Lucene và cách Spring MVC gửi từng phần văn bản bằng SSE.

### 6. Tự làm và kiểm tra

Nếu dịch vụ tạo vector không dùng được, nhưng kết quả theo từ vẫn là X rồi Y, hai đoạn đứng theo thứ tự nào? Có phải lúc đó toàn bộ hệ thống không thể tìm tài liệu?

**Lời giải**

Chỉ còn điểm của nhánh từ nên X đứng trước Y. DocumentSearch có thể trả kết quả từ khóa kèm lý do thiếu kết quả theo nghĩa. Khả năng tìm tài liệu và khả năng gọi mô hình sinh câu trả lời cần kiểm tra độc lập.

[↑ Mục lục](#muc-luc) · [Đọc sâu 28 · Spring AI, Lucene, tìm kiếm kết hợp, SSE và MCP](#sau-28) · [Bài 29 →](#kiem-thu)

---

<a id="kiem-thu"></a>

## Bài 29 · Viết test phát hiện một lỗi mà phép đếm vẫn cho qua

### 1. Bài toán

Bạn muốn trả trang đầu gồm 43 và 42, trang sau gồm 41 như bài 10. Nếu chỉ kiểm tra trang đầu có hai phần tử thì một triển khai sai vẫn có thể vượt qua. Cần thêm những kiểm tra nào?

### 2. Khái niệm cần biết

Một **test** có ba phần. Chuẩn bị dữ liệu đã biết. Thực hiện hành vi cần kiểm. So kết quả quan sát được với điều dự đoán độc lập. Khi có thể, viết expected từ ví dụ tay trước khi đọc code tính kết quả.

**Unit test** kiểm một phần nhỏ, ví dụ phép giao trong Reach. **Test tích hợp** kiểm nhiều bộ phận cùng nối đúng với nhau, ví dụ gửi HTTP mô phỏng qua MVC, đọc cơ sở dữ liệu rồi kiểm JSON.

### 3. Ví dụ đầu vào

Giả sử vô tình dùng ID đầu tiên 43 làm mốc thay cho 42. Dự đoán theo hai phiên bản.

| Bản | ID hiển thị ở trang 1 | Mốc trả về | ID trả ở trang 2 |
|---|---|---|---|
| Mong muốn | 43, 42 | 42 | 41 |
| Có lỗi | 43, 42 | 43 | 42, 41 |

### 4. Theo dõi từng bước

1. Kiểm tra số lượng trang đầu. Hai phiên bản đều đạt.
2. Kiểm tra hai ID và thứ tự. Cả hai vẫn đạt.
3. Kiểm tra mốc bằng ID cuối đã hiển thị. Phiên bản sai bị phát hiện ngay ở đây.
4. Gửi tiếp **mốc nhận từ phản hồi**. Nếu tự truyền số 42 cố định trong test, bạn có thể bỏ sót chính lỗi tạo mốc.
5. Kiểm tra trang cuối còn một ID, không chồng với trang trước và page là null. Bây giờ đã kiểm được cả liên hệ giữa hai yêu cầu.

### 5. Đối chiếu mã nguồn

Mở [DocTrangTest](#lab-trang). `first.at("/tasks/1/id")` đọc ID của phần tử thứ hai do chỉ số bắt đầu ở 0. `ids[1]` là ID thứ hai trong ba lần lưu. Dùng ID lấy từ dữ liệu tạo trong test giúp bài chạy được cả khi số thứ tự của database thay đổi.

So với [PhamViTest](#lab-quyen). Bài đó chỉ tạo các đối tượng Java, không cần Spring. Nếu lỗi xảy ra ở phép giao hai tập, chạy bài này trước để giảm số thành phần phải điều tra.

### 6. Tự làm và kiểm tra

Dùng mốc 41 thay vì 42. Trang sau không có dòng trùng với trang đầu. Liệu đã có thể kết luận phân trang đúng chưa?

**Lời giải**

Chưa. Điều kiện `id < 41` bỏ mất chính hàng 41. Kiểm tra thêm rằng ghép hai trang nhận đúng 43, 42, 41, không lặp và không thiếu. Một thuộc tính đúng như “không lặp” mới chỉ chứng minh một phần yêu cầu.

[↑ Mục lục](#muc-luc) · [Đọc sâu 29 · Kiểm thử, điều tra khi JVM chưa thoát và đo hiệu năng](#sau-29) · [Bài 30 →](#he-sinh-thai)

---

<a id="he-sinh-thai"></a>

## Bài 30 · Phân biệt Java, Spring Framework, Spring Boot và thư viện kết nối

### 1. Bài toán

Trong một lần gọi API có thể thấy Java, Spring, JDBC, H2, PostgreSQL và RocksDB. Từng cái làm việc gì? Nếu đặt sai điều kiện SQL, nên sửa ở đâu?

### 2. Khái niệm cần biết

Bắt đầu ở hành vi bạn muốn thay đổi. **Ngôn ngữ** cho phép diễn tả logic. **Framework** tổ chức cách gọi các phần của ứng dụng. **Driver** triển khai giao tiếp với một hệ quản trị cụ thể. **Engine** là bộ máy thực sự lưu hoặc tìm dữ liệu.

Ví dụ, JDBC là giao diện Java chuẩn cho SQL. Spring Data JDBC giúp viết repository dựa trên hệ sinh thái đó. H2 hoặc PostgreSQL thực thi SQL. Với đỉnh và cạnh, dự án dùng thư viện Java của RocksDB gọi tới mã native.

### 3. Ví dụ đầu vào

Dùng hai yêu cầu riêng cho cùng một đồ thị.

```text
A. Xem danh sách các tác vụ thành công
B. Tìm các cạnh đi ra từ An
```

Cả hai đều có thể bắt đầu bằng HTTP và dùng quyền. Giả sử đã có thông tin đồ thị, ta tập trung vào thao tác đọc dữ liệu chính ở mỗi yêu cầu.

### 4. Theo dõi từng bước

| Việc cần làm | Công nghệ nhận trách nhiệm | Ví dụ đã học |
|---|---|---|
| Mô tả đối tượng, danh sách, điều kiện | Java | Task, List, if, Stream |
| Tạo các thành phần phụ thuộc nhau | Spring Framework | Tiêm TaskService vào constructor TasksApi |
| Đọc cấu hình và chọn thành phần khi khởi động | Spring Boot và cấu hình của dự án | Điều kiện bật CompatApi |
| Chọn phương thức nhận GET | Spring MVC | `TasksApi.list` |
| Kiểm tra danh tính và quyền | Spring Security và luật của dự án | `@Allow`, Permissions |
| Đọc hàng tác vụ theo điều kiện của A | Spring Data JDBC, JDBC driver, database SQL | `TaskRepository.older` |
| Tìm vùng khóa chứa cạnh của B | Mã đồ thị, Codec và RocksDB | Prefix ở bảng OUT |

Nếu sửa `id < :before` thì tìm câu SQL của A. Nếu khóa của An trùng vùng quét của Anh, quay lại quy tắc mã hóa trong B. Nếu controller hoàn toàn không đăng ký, quay về bài 8 trước cả hai nhánh.

### 5. Đối chiếu mã nguồn

Tự dò [pom.xml](../graph-server/pom.xml) rồi tìm một chỗ sử dụng thật. Với JDBC hãy mở [`TaskRepository`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java). Với RocksDB hãy mở [`StoreEngine`](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java). Cùng dùng Java không có nghĩa hai kho cùng tham gia một giao dịch.

[Phần học mở rộng](#sau-30) cho các bài thử JPA, Hibernate, Spring Batch, Redis, WebFlux, Docker và quan sát ứng dụng. Chọn một chủ đề dựa trên câu hỏi cụ thể, chẳng hạn kiểm tra SQL thật với PostgreSQL nếu hành vi trên H2 chưa đủ để kết luận.

### 6. Tự làm và kiểm tra

Một đồng nghiệp nói “TaskRepository là interface và không thấy lớp cài đặt, vậy chắc chắn dự án dùng Hibernate”. Dữ kiện nào đủ để kiểm tra lại nhận định đó?

**Lời giải**

Đọc import của annotation Query và các dependency trong POM. TaskRepository dùng `org.springframework.data.jdbc.repository.query.Query`. Spring Data JDBC cũng tạo đối tượng cho interface. Hình thức interface riêng lẻ không xác định công nghệ truy cập dữ liệu. Cần xem ở lớp sử dụng và cấu hình.

[↑ Mục lục](#muc-luc) · [Đọc sâu 30 · Hệ sinh thái Java và Spring nên học tiếp theo nhu cầu](#sau-30) · [Bài 31 →](#lo-trinh)

---

<a id="lo-trinh"></a>

## Bài 31 · Tự thiết kế phép đếm hàng xóm phân biệt và bảo vệ kết quả

### 1. Bài toán

Đề bài cuối khóa là đếm xem mỗi người có quan hệ với bao nhiêu **người khác nhau**. Tính cả chiều đi và chiều đến. Hai chiều giữa cùng một cặp vẫn chỉ tính một người. Không tính chính mình. Với người cô lập phải trả 0.

### 2. Khái niệm cần biết

**Đặc tả** là tập quy tắc quyết định đáp án đúng. **Bản đối chứng** là cách tính độc lập, đơn giản đến mức kiểm tra được bằng tay. **Bất biến** là quan hệ luôn phải đúng khi các điều kiện đầu vào được giữ. Chúng giúp bạn bắt lỗi khi chuyển từ Java dễ đọc sang mảng tối ưu.

### 3. Ví dụ đầu vào

Quay lại đúng năm người của bài 1. Chưa xem hàm `simple()` vội. Với từng người, lập hai cột danh sách vào và ra, sau đó gộp bằng Set như bài 5.

| Người | Đi ra | Đi vào | Tập sau khi gộp |
|---|---|---|---|
| An | Bình | Chi, Dung | Bình, Chi, Dung |
| Bình | Chi | An | Chi, An |
| Chi | An | Bình | An, Bình |
| Dung | An | ∅ | An |
| Em | ∅ | ∅ | ∅ |

### 4. Theo dõi từng bước

1. Tạo một Set rỗng cho mỗi đỉnh, kể cả Em. Duyệt từng cạnh u → v. Nếu u khác v, thêm v vào tập của u và u vào tập của v.
2. Đọc kích thước theo thứ tự An, Bình, Chi, Dung, Em. Kết quả là **3, 2, 2, 1, 0**.
3. Tổng bằng 8 vì mỗi cặp phân biệt đóng góp cho hai đầu. Thêm Bình → An vẫn phải cho đúng bộ số đó. Đây là ca bắt lỗi đếm cạnh thay vì đếm người.
4. Chuyển sang cách lưu trong RAM của bài 22. Việc gộp hai chiều, bỏ trùng và bỏ tự nối đã có trong `network.simple()`. Giờ chỉ cần lấy hiệu hai mốc cho từng đỉnh.
5. So theo ID người để hai thứ tự duyệt khác nhau không tạo báo lỗi giả. Sau khi đúng mới thử chia việc cho nhiều luồng.

### 5. Đối chiếu mã nguồn

Đọc [`Network`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java) → [`distinct`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java#L63) → [`degree`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java#L40). Mở [gợi ý cài đặt và tiêu chí đồ án](#do-an) sau khi đã viết bản đối chứng. Nếu đăng ký chức năng mới, dùng tên riêng và kiểm tra cả đường gọi qua API như [`AlgorithmApiTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L39).

Bước cuối, hãy tự giải thích vì sao lời gọi `job.load(null)` có chi phí khác với `links.degree(v)`. Một bên đọc cả mạng. Bên kia lấy hiệu hai số trên mảng đã chuẩn bị.

### 6. Tự làm và kiểm tra

Không thêm đỉnh, chỉ thêm cạnh Em → Em vào dữ liệu thử cho phép tự nối. Dự đoán kết quả. Nếu tổng vẫn là số chẵn thì đã đủ kết luận thuật toán đúng chưa?

**Lời giải**

Đáp án vẫn là 3, 2, 2, 1, 0 vì Em chỉ nối tới chính mình. Chỉ kiểm tra tổng chẵn chưa đủ. Ví dụ bỏ sót cả cặp Dung và An cũng làm tổng giảm 2 nhưng vẫn chẵn. Cần so từng ID với bản đối chứng. Khi giải thích được điều này, hãy làm [đề tự kiểm](#tu-kiem) và dùng [lộ trình tuần](#ke-hoach-hoc) để chọn phần cần ôn.

[↑ Mục lục](#muc-luc) · [Đọc sâu 31 · Lộ trình 16 tuần, đồ án, câu hỏi tự kiểm và bảng thuật ngữ](#sau-31) · [Làm đề tự kiểm →](#tu-kiem)

---

<a id="thu-vien"></a>

## Phần B · Đọc sâu và thực hành

Mỗi chương dưới đây cùng số với bài ở phần A. Dùng phần này để đọc trọn lớp Java, đối chiếu thử nghiệm, khảo sát trường hợp biên hoặc làm đồ án. Các kết quả kiểm thử có mốc phiên bản riêng ở [chương 29](#sau-29).

**Java từ chương trình đầu tiên tới nhiều luồng**

- [Chương 01 · Bản đồ hệ thống và cách học qua một đồ thị](#sau-01)
- [Chương 02 · JDK, bytecode, JVM và Maven từ dòng lệnh tới ứng dụng](#sau-02)
- [Chương 03 · Java từ đầu bằng chương trình quản lý năm người](#sau-03)
- [Chương 04 · Mô hình đối tượng, kiểu dữ liệu và cách thiết kế API Java](#sau-04)
- [Chương 05 · Collections, generics, lambda, ngoại lệ và I/O](#sau-05)
- [Chương 06 · Luồng, Java Memory Model và vòng đời công việc](#sau-06)

**Spring Framework, Spring Boot, HTTP và SQL**

- [Chương 07 · Spring Framework từ Java thuần tới IoC, bean và AOP](#sau-07)
- [Chương 08 · Spring Boot khởi động, cấu hình và kết nối các thư viện](#sau-08)
- [Chương 09 · Từ React qua HTTP, Servlet và Spring MVC tới JSON](#sau-09)
- [Chương 10 · SQL, JDBC, Spring Data, Flyway và giao dịch](#sau-10)
- [Chương 11 · Spring Security, session, token và quyền đến từng nhãn](#sau-11)
- [Chương 12 · Một yêu cầu tạo đồ thị đi xuyên qua các module](#sau-12)
- [Chương 13 · Nghiên cứu năm file ingest và tối ưu một API có thật](#sau-13)

**Mô hình dữ liệu và cách xây kho đồ thị**

- [Chương 14 · Mô hình property graph, schema và danh tính đỉnh cạnh](#sau-14)
- [Chương 15 · Bên trong store, từ Java đến RocksDB và ổ đĩa](#sau-15)
- [Chương 16 · Đọc một khóa hex và tự giải mã cạnh An → Bình](#sau-16)
- [Chương 17 · Tự thiết kế chỉ mục, chọn khoảng quét và xây lại khi đang ghi](#sau-17)
- [Chương 18 · Snapshot, khóa, ghi song song, phục hồi sau sự cố và backup](#sau-18)
- [Chương 19 · Thực hành tích hợp từ Spring bean tới cạnh vật lý và truy vấn](#sau-19)

**Truy vấn, tác vụ và thuật toán**

- [Chương 20 · Bên trong Cypher và Gremlin, từ cú pháp tới kế hoạch thực thi](#sau-20)
- [Chương 21 · Tác vụ nền, hủy việc, chạy lại và cách lưu kết quả OLAP](#sau-21)
- [Chương 22 · Nạp mạng vào RAM, mảng CSR, phân việc và dự trù bộ nhớ](#sau-22)
- [Chương 23 · BFS, BFS hai đầu, Dijkstra và cách dựng lại đường đi](#sau-23)
- [Chương 24 · Tính tay PageRank, PPR và năm phép đo độ trung tâm](#sau-24)
- [Chương 25 · Thành phần liên thông, tam giác, độ tương tự và cộng đồng](#sau-25)
- [Chương 26 · Tra cứu toàn bộ 53 mục đăng ký thuật toán theo mã nguồn](#sau-26)

**Kết nối, kiểm thử và đồ án**

- [Chương 27 · Kết nối file, JDBC, WebHDFS, đồ thị và Kafka qua một luồng ETL](#sau-27)
- [Chương 28 · Spring AI, Lucene, tìm kiếm kết hợp, SSE và MCP](#sau-28)
- [Chương 29 · Kiểm thử, điều tra khi JVM chưa thoát và đo hiệu năng](#sau-29)
- [Chương 30 · Hệ sinh thái Java và Spring nên học tiếp theo nhu cầu](#sau-30)
- [Chương 31 · Lộ trình 16 tuần, đồ án, câu hỏi tự kiểm và bảng thuật ngữ](#sau-31)

---

<a id="sau-01"></a>

## Chương 01 · Bản đồ hệ thống và cách học qua một đồ thị

[← Bài 01 từng bước](#danh-gia) · [Mục lục chuyên sâu](#thu-vien)

**Câu hỏi dẫn đường.** Khi bấm “Tìm đường từ Dung tới Chi”, vì sao máy chủ biết được cạnh nào được phép đọc, tìm theo thứ tự nào, lúc nào nên dừng và phải đóng tài nguyên gì? Mỗi chương giải quyết một phần của câu này. Cuối sách bạn sẽ tự kiểm chứng câu trả lời từ HTTP tới byte lưu trên đĩa.

### 1.1. Bộ dữ liệu xuyên suốt

Lấy đúng tình huống ở [`AlgorithmApiTest.create`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L63). Mỗi đỉnh mang nhãn `người`, thuộc tính `tuổi` bằng 20 và ID tùy chọn dạng chuỗi. Mỗi mũi tên là một cạnh `quen` có hướng. Em là một đỉnh có thật, không có cạnh.

```text
Dung ───→ An ───→ Bình       Em
          ↑         │
          └── Chi ←─┘
```

| ID | Đỉnh đi tới trực tiếp | Bậc ra | Bậc vào | Số cạnh ít nhất từ Dung theo chiều đi |
|---|---|---:|---:|---|
| An | Bình | 1 | 2 | 1 |
| Bình | Chi | 1 | 1 | 2 |
| Chi | An | 1 | 1 | 3 |
| Dung | An | 1 | 0 | 0 |
| Em | ∅ | 0 | 0 | Không tới được |

Gọi tập đỉnh là V, tập cạnh là E. Khi viết O(V + E), ta dùng V và E theo nghĩa số phần tử. Hai bất biến đầu tiên là tổng bậc ra và tổng bậc vào đều bằng 4. Mỗi cạnh đóng góp một lần ở nguồn và một lần ở đích. Đọc hai danh sách mà đếm thành tám quan hệ là lỗi ở cách diễn giải dữ liệu.

**Bài đoán.** Đảo chiều toàn bộ mũi tên, số cạnh có đổi không? Đường Dung đến Chi còn không? Nếu bỏ chiều thì sao? Số cạnh vẫn là bốn. Khi đảo, Dung không còn cạnh đi ra. Khi bỏ chiều, Dung → An → Chi chỉ mất hai bước. Cần xác định hướng trước khi đánh giá một thuật toán.

### 1.2. Vì sao một tính năng dùng đến nhiều công nghệ?

```text
Trình duyệt React    ─ HTTP + JSON ─→   Spring Security → Spring MVC
                                                            │
                                              Service của miền nghiệp vụ
                                               ├─ Spring Data JDBC → H2 / PostgreSQL
                                               ├─ Graphs → GraphStore → RocksDB JNI
                                               ├─ QueryRunner → Gremlin / Cypher
                                               └─ TaskRunner → Job → Network → Results
Nguồn nhập           ─ RowReader ───→   Importer → GraphEditor
Tài liệu             ─ PDFBox ──────→   văn bản → SQL → chỉ mục Lucene
Hỏi đáp              ─ Spring AI ───→   mô hình được cấu hình → SSE về giao diện
```

Đây là **bản đồ các đường đi có thể có**. Một yêu cầu chọn những nhánh cần thiết. Ví dụ đếm cạnh không cần mô hình AI. Tạo một tài khoản không cần nạp đồ thị vào RAM. Mũi tên mô tả luồng xử lý, các quy tắc import Java cụ thể nằm ở `package-info.java`.

Bạn có hai hướng học trong cùng một ứng dụng. Hướng **Java backend** gồm HTTP, xác thực, phân quyền, SQL, giao dịch, chạy nền và kiểm thử. Hướng **kỹ thuật hệ thống** gồm cách biểu diễn dữ liệu bằng byte, snapshot, chỉ mục, tranh chấp khi ghi, quản lý bộ nhớ và thuật toán song song. Giá trị lớn nhất nằm ở các tình huống hai hướng này gặp nhau, ví dụ người dùng hủy tác vụ PageRank khi các luồng khác đang tính.

| Mảng | Mức độ có thể luyện ở đây | Bằng chứng và giới hạn |
|---|---|---|
| Java Core và cấu trúc dữ liệu | Rất sâu | Từ `record` và generic đến so sánh mảng byte, hàng đợi ưu tiên, cấu trúc đồ thị nén và xử lý luồng dữ liệu. |
| Spring Boot dành cho backend | Sâu | Một ứng dụng thật có MVC, dependency injection, Security, Data JDBC, giao dịch, sự kiện, lịch chạy và Actuator. Phần Bean Validation bằng annotation còn ít ví dụ. |
| SQL và độ nhất quán | Sâu | Khóa hàng, cập nhật có điều kiện, migration, rollback, phối hợp SQL với thư mục RocksDB. Cần học thêm phân tích kế hoạch SQL trên PostgreSQL. |
| Concurrency và JVM | Sâu về thực hành | Có thread pool, luồng ảo, hủy, timeout, quota. Muốn kết luận về GC, bộ nhớ native và nút thắt hiệu năng cần đo riêng. |
| Kiểm thử | Rất đáng học | Có kiểm thử API, ranh giới module, dữ liệu ngẫu nhiên, so với cách tính độc lập, khởi động lại và dừng tiến trình con. |
| Tích hợp dữ liệu và AI | Nhiều ví dụ | Kafka client, JDBC, Lucene, Spring AI, SSE, MCP. Độ đúng của mô hình thật cần đánh giá riêng. |
| Hệ phân tán và triển khai | Có mã để đọc, các bài thực hành dùng một máy | [Module cluster](../graph-server/src/main/java/vn/graphplatform/cluster/package-info.java) dùng Apache Ratis khi bật cấu hình cụm. Xem [thứ tự áp dụng thay đổi](#nhat-ky-chung) và đối chiếu [kế hoạch](KE-HOACH.md) với mã. |

### 1.3. Đọc đúng kiến trúc trước khi học

[Pom Maven](../graph-server/pom.xml) khai báo Java 25, Spring Boot 4.2.1, Spring Modulith 2.2.0 và Spring AI 2.1.1. Ở bản mã dùng để kiểm tra bài thực hành lúc 09:55 ngày 24/12/2026 (UTC+7), khi đếm cả `package-info.java` và loại trừ các lớp bài tập, thư mục chính có **501 file Java, 41.685 dòng** và thư mục test có **73 file Java, 13.419 dòng**. Số dòng gồm chú thích và dòng trống. Có **8 migration SQL** và **14 package cấp đầu khai báo `@ApplicationModule`**.

| Nhóm | Module | Câu hỏi mà nhóm này trả lời |
|---|---|---|
| Lõi đồ thị | `schema`, `element`, `query`, `algorithm` | Dữ liệu có dạng gì, lưu thế nào, hỏi và tính được gì? |
| Chức năng hỗ trợ | `graph`, `task`, `ingest`, `ai` | Ai quản lý đồ thị, chạy việc lâu, nạp dữ liệu và hỏi bằng ngôn ngữ tự nhiên? |
| Dùng chung cho sản phẩm | `auth`, `operations` | Ai được làm gì, ai đã làm và hệ thống đang hoạt động ra sao? |
| Hạ tầng và tương thích | `store`, `common`, `compat`, `cluster` | Ai quản lý RocksDB, quy ước HTTP, giao thức HugeGraph và việc phối hợp nhiều máy? |

Đây là **modular monolith**. Một dự án Maven đóng gói một ứng dụng Spring Boot. Các module là ranh giới bên trong ứng dụng. Chẳng hạn [`algorithm/package-info.java`](../graph-server/src/main/java/vn/graphplatform/algorithm/package-info.java) cho phép dùng `query::engine`, còn [`query/engine/package-info.java`](../graph-server/src/main/java/vn/graphplatform/query/package-info.java) công bố phần đó bằng `@NamedInterface`. [`ModuleTest`](../graph-server/src/test/java/vn/graphplatform/architecture/ModuleTest.java) dùng Spring Modulith kiểm tra phụ thuộc và ArchUnit tìm vòng phụ thuộc bên trong. Giới hạn 15 file mỗi thư mục trong bài test là quy ước riêng của tác giả.

**Thử đọc một ranh giới cụ thể.** [`store/bytes/package-info.java`](../graph-server/src/main/java/vn/graphplatform/store/bytes/package-info.java) công bố giao diện có tên `bytes`. `element/package-info.java` (bản cũ, `element/package-info.java#L9`) cho phép phụ thuộc `store::bytes`. Nhờ đó Codec được phép gọi ByteWriter. Ở đây `bytes` là một tập API công khai của module store. Nếu tách một lớp sang package con, cần kiểm tra cả import của Java lẫn quy tắc Modulith. Hai việc này được kiểm tra ở hai thời điểm khác nhau là biên dịch và chạy ModuleTest.

**Một chỗ dễ nhầm khi đọc tài liệu.** [THIET-KE.md](THIET-KE.md) tóm tắt 10 miền và 2 phần kỹ thuật. Mã hiện còn có `compat` (bản cũ, `compat/package-info.java`), lớp chuyển đổi giao thức HugeGraph. [COT-LOI.md](COT-LOI.md) liệt kê 7 bảng, trong khi [`Table`](../graph-server/src/main/java/vn/graphplatform/store/model/Table.java) đã có thêm `NOTE` để lưu thông tin như vị trí nhập dữ liệu. Khi vẽ lại hệ thống hãy dùng mã hiện tại làm căn cứ.

### 1.4. Phân biệt bốn cách tổ chức thường bị gọi chung là module

| Khái niệm | Đơn vị | Trong dự án |
|---|---|---|
| Java package | Không gian tên, quyền truy cập package-private | `vn.graphplatform.algorithm.olap.engine` |
| Maven module | Đơn vị build có POM | Backend có một POM chính. |
| Java Platform Module System | Khai báo `module-info.java`, `requires`, `exports` | Đây không phải cơ chế chia 14 phần hiện tại. |
| Spring Modulith | Ranh giới tính năng trong một ứng dụng, có kiểm tra phụ thuộc | `@ApplicationModule` và `@NamedInterface`. |

**Cách học.** Trước mỗi lần debug, ghi ra đầu vào, trạng thái dự kiến, kết quả và lỗi có thể xảy ra. Sau khi chạy, sửa giả thuyết bằng bằng chứng. Đọc một test trước để biết luật cần giữ, sau đó mới đọc implementation. Mỗi lần thay đổi, hỏi “Nếu bỏ đoạn này thì test nào sẽ phát hiện?”.

[↑ Mục lục](#muc-luc) · [Ôn bài 01](#danh-gia) · [Chương 02 →](#sau-02)

---

<a id="sau-02"></a>

## Chương 02 · JDK, bytecode, JVM và Maven từ dòng lệnh tới ứng dụng

[← Bài 02 từng bước](#jdk) · [Mục lục chuyên sâu](#thu-vien)

### 2.1. Một file Java đi qua đâu?

```text
BuoiDau.java → javac → BuoiDau.class + BuoiDau$Canh.class
                       ↓
                bộ nạp lớp → kiểm tra, liên kết, khởi tạo
                       ↓
              JVM chạy main → tạo đối tượng → gọi phương thức
```

**JDK** là bộ công cụ phát triển. `javac` dịch mã nguồn, `java` khởi chạy, `javap` đọc cấu trúc class, `jcmd` phục vụ chẩn đoán và `jar` đóng gói. **JVM** là máy ảo thực hiện bytecode. Khái niệm **JRE** chỉ môi trường chạy và các thư viện cần thiết. Với dự án này, dùng JDK 25 cho cả biên dịch lẫn thực hành.

Một class được tải khi cần. JVM xác minh bytecode, chuẩn bị trường static, giải quyết tham chiếu theo cơ chế liên kết, rồi chạy phần khởi tạo lớp khi phát sinh nhu cầu khởi tạo. Việc đọc tên một lớp trong mã chưa có nghĩa constructor đã chạy. Ví dụ [khối static của StoreEngine](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java) nạp thư viện native. Phân biệt lỗi khi nạp lớp với lỗi khi mở thư mục chứa dữ liệu.

### 2.2. Chuẩn bị môi trường Windows

Chạy từ thư mục `graph-platform/graph-server`. Kiểm tra đúng JDK bằng `mvn -v` vì JDK của IDE và của Maven có thể khác nhau. Nếu Maven đã dùng Java 25, bỏ qua hai dòng đặt biến. Đường dẫn dưới đây là JDK 25 đã tìm thấy trên máy này, có thể thay bằng JDK 25 khác.

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Data360Lab\Services\jdk25"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -v
mvn "-Dtest=ApiTest#wholeWay" test
```

Hai biến chỉ áp dụng cho phiên PowerShell hiện tại và tiến trình con. Khi muốn dừng ở breakpoint, dùng **Debug Test** tại `wholeWay()` trong IDE với JDK 25. Bài test dùng [`AppTest`](../graph-server/src/test/java/vn/graphplatform/support/AppTest.java), H2 trong bộ nhớ, RocksDB tạm và MockMvc. Không phải khởi động giao diện hay tự chuẩn bị tài khoản.

Kiểm tra thêm bằng `Get-Command java,javac,mvn` và `java -version`. Trong VS Code, chọn JDK cho project từ **Java: Configure Java Runtime** nếu cần. Lệnh Maven chạy trong terminal phụ thuộc môi trường của terminal. Mở terminal mới để bỏ thay đổi tạm thời. Bản hướng dẫn dùng Maven sẵn trên máy, không yêu cầu Maven Wrapper.

| Hiện tượng | Xem bằng chứng nào trước? | Lớp vấn đề |
|---|---|---|
| `release version 25 not supported` | Dòng Java trong `mvn -v` và `java.version` của POM | Compiler đang dùng |
| `UnsupportedClassVersionError` | So phiên bản JVM chạy với bản dùng biên dịch | Định dạng class |
| `ClassNotFoundException` | Kiểm tra tên đầy đủ, classpath và dependency scope | Nạp lớp theo tên |
| `NoSuchMethodError` | So phiên bản jar lúc compile và runtime | Không tương thích nhị phân |
| `UnsatisfiedLinkError` | Xem kiến trúc CPU, OS, thư viện native và lỗi gốc | JNI |
| Spring báo lỗi tạo bean | Đọc chuỗi `Caused by` và constructor được gọi | Phụ thuộc hoặc khởi tạo tài nguyên |

### 2.3. JVM quản lý dữ liệu thế nào?

Khi phương thức chạy, frame chứa biến cục bộ và operand stack phục vụ tính toán. Mỗi luồng có chuỗi frame riêng. Đối tượng và mảng trong mô hình JVM được cấp phát trên heap dùng chung. Biến cục bộ `List<String> names` chứa tham chiếu. Hai tham chiếu có thể dẫn tới cùng một danh sách. HotSpot có thể tối ưu cách hiện thực khi không làm thay đổi hành vi quan sát được.

- **Class metadata** mô tả kiểu, trường và phương thức. Trong HotSpot, nhiều metadata nằm trong metaspace. **JIT** biên dịch những đoạn chạy thường xuyên sang mã máy. Đo lần gọi đầu có thể gồm cả chi phí tải lớp và khởi động.
- **GC** thu hồi đối tượng không còn đường tham chiếu mạnh từ các gốc sống. Khi map singleton còn giữ hàng triệu kết quả, GC có lý do để giữ chúng. Tự đặt biến cục bộ thành `null` không xử lý được map vẫn đang chứa dữ liệu.
- **Native memory** gồm tài nguyên bên ngoài heap Java. Một đối tượng Java nhỏ có thể quản lý bộ đệm C++ lớn. `-Xmx` giới hạn heap JVM. Process còn dùng stack, metaspace, code cache và tài nguyên RocksDB. Xem [mô hình bộ nhớ và frame trong đặc tả JVM 25](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html).
- **Lỗi stack và heap** cần chẩn đoán khác nhau. DFS đệ quy trên đường quá dài có thể làm tràn stack. Tạo quá nhiều mảng cạnh có thể làm cạn heap. [Tarjan trong Components](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java) chuyển trạng thái gọi đệ quy sang mảng tường minh để xử lý đường dài.

### 2.4. Maven giải quyết hai bài toán

Trong [pom.xml](../graph-server/pom.xml), lần lượt tìm parent Spring Boot, thuộc tính phiên bản, BOM của Spring AI và Modulith, dependency và plugin. BOM quản lý nhóm phiên bản, còn dependency mới đưa thư viện vào dự án. So sánh driver PostgreSQL ở scope `runtime`, `spring-kafka-test` ở scope `test` và Kafka Clients dùng trong mã chính.

- `mvn -v` xác nhận Maven dùng JDK nào. Trên máy đã kiểm tra, Maven mặc định chạy Java 21 trong khi dự án biên dịch với Java 25.
- `mvn test` chạy đến pha kiểm thử. Surefire trong dự án đặt `-Xmx512m` cho JVM test cùng tùy chọn native access phục vụ RocksDB. Đó là cấu hình test, chưa phải ngân sách bộ nhớ của máy chủ khi triển khai.
- `mvn dependency:tree` giúp tìm thư viện nào kéo theo phiên bản phụ thuộc đang dùng. Bài tập là tìm đường dẫn tới TinkerPop, Lucene và Jackson.
- `mvn package` đi tiếp đến đóng gói. Xem `spring-boot-maven-plugin` và phần manifest của `maven-jar-plugin`. Giao diện [React và TypeScript](../graph-ui/package.json) có quy trình build riêng, cấu hình `graph.ui.directory` trỏ tới thư mục build.

Hãy tách **thư viện của chương trình** và **plugin chạy lúc build**. RocksDB JNI thuộc nhóm đầu. Surefire chạy test thuộc nhóm sau. `groupId:artifactId:version` xác định tọa độ artifact. `parent` cung cấp cấu hình được kế thừa, `dependencyManagement` đặt chính sách phiên bản. Một dependency bắc cầu do thư viện khác kéo vào. `exclusions` trên `gremlin-core` là ví dụ cụ thể khi loại một cầu nối logging bị trùng.

Theo [vòng đời Maven](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html), gọi một phase sẽ đi qua các phase trước trong cùng lifecycle. `test` cần mã chính và mã test đã compile. `package` tạo artifact. `verify` đi tiếp tới kiểm tra đã cấu hình. `install` cài artifact vào repository Maven cục bộ. `clean` thuộc lifecycle riêng, xóa đầu ra build, nên lưu báo cáo cần so sánh trước khi dùng.

**Bài thực hành.** Trong `graph-server`, chạy `mvn compile`, tìm `target/classes/vn/graphplatform/GraphPlatformApplication.class`, rồi chạy lệnh dưới đây.

```powershell
javap -classpath target/classes -c vn.graphplatform.GraphPlatformApplication
mvn dependency:tree "-Dincludes=org.rocksdb:rocksdbjni"
```

Tìm `invokestatic` gọi `SpringApplication.run`. Khi IDE hiển thị dependency nhưng Maven báo thiếu, đọc dependency tree của chính module đang build. Tùy chọn `-o` chỉ phù hợp khi máy đã có đủ dependency và plugin cần cho lệnh đó.

[↑ Mục lục](#muc-luc) · [Ôn bài 02](#jdk) · [Chương 03 →](#sau-03)

---

<a id="sau-03"></a>

## Chương 03 · Java từ đầu bằng chương trình quản lý năm người

[← Bài 03 từng bước](#java) · [Mục lục chuyên sâu](#thu-vien)

### 3.1. Đọc một chương trình ngắn

Tạo file `BuoiDau.java` trong thư mục thực hành trống ngoài `src`. Lưu UTF-8. Chương này chỉ cần JDK. Chương 23 sử dụng lại file này. Đọc lần một để đoán số cạnh, lần hai để tìm chỗ tạo danh sách mới và lần ba để tự viết lại.

```java
import java.util.*;

public class BuoiDau {
    record Canh(String tu, String den) {
        Canh {
            if (tu == null || den == null || tu.isBlank() || den.isBlank())
                throw new IllegalArgumentException("Thiếu đầu cạnh");
        }
    }

    static Map<String, List<String>> lapBang(List<Canh> cacCanh) {
        Map<String, List<String>> di = new LinkedHashMap<>();
        for (Canh e : cacCanh) {
            di.computeIfAbsent(e.tu(), k -> new ArrayList<>()).add(e.den());
            di.computeIfAbsent(e.den(), k -> new ArrayList<>());
        }
        return di;
    }

    public static void main(String[] args) {
        var di = lapBang(List.of(new Canh("An", "Bình"), new Canh("Bình", "Chi"),
            new Canh("Chi", "An"), new Canh("Dung", "An")));
        di.put("Em", new ArrayList<>());
        long tongBacRa = di.values().stream().mapToLong(List::size).sum();
        System.out.println(di);
        System.out.println(di.size() + " đỉnh, " + tongBacRa + " cạnh");
        if (di.size() != 5 || tongBacRa != 4) throw new AssertionError();
    }
}
```

```powershell
javac -encoding UTF-8 BuoiDau.java
java -cp . BuoiDau
```

Kết quả mong đợi trong terminal hỗ trợ UTF-8

```text
{An=[Bình], Bình=[Chi], Chi=[An], Dung=[An], Em=[]}
5 đỉnh, 4 cạnh
```

**Đi từng lệnh.** `import java.util.*` cho phép dùng các tên như `Map` và `List`. `public class BuoiDau` đặt tên lớp công khai trùng tên file. `main` là điểm vào. `static` cho phép gọi phương thức qua lớp. `void` cho biết không trả dữ liệu. `String[] args` nhận tham số dòng lệnh. Trong dự án [`GraphPlatformApplication`](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java) chuyển mảng đó cho Spring Boot.

`new Canh("An", "Bình")` khởi tạo một bản ghi. Constructor dạng gọn chạy phần kiểm tra trước khi gán hai thành phần. Nếu `tu` bằng `null`, toán tử `||` dừng trước lời gọi `tu.isBlank()`. Đổi thứ tự hai phép kiểm có thể tạo `NullPointerException`. `throw` kết thúc luồng xử lý thông thường và chuyển ngoại lệ ra nơi gọi.

`lapBang` nhận **một giá trị tham chiếu** đến danh sách cạnh. `Map` là hợp đồng, `LinkedHashMap` là cách thực hiện. Ở lần đầu gặp An, `computeIfAbsent` tạo danh sách rỗng rồi `add` chèn Bình. Lần gặp Bình tiếp theo tận dụng danh sách đã tồn tại. Dòng thứ hai của vòng lặp bảo đảm đỉnh chỉ có cạnh vào vẫn có một dòng. Muốn biết đỉnh cô lập Em, phải lấy từ danh sách đỉnh riêng. Đây cũng là lý do [Job.read](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L106) đọc cả đỉnh lẫn cạnh.

### 3.2. Biến, phép tính và kiểu dữ liệu

| Thử dự đoán | Kết quả | Vì sao quan trọng |
|---|---|---|
| `5 / 2` và `5 / 2.0` | `2` và `2.5` | Chia nguyên mất phần thập phân. Dùng `1.0 / n` khi tạo phân bố xác suất. |
| `int n = 100_000` rồi `long s = n * n` | Sai so với 10 tỷ | Phép nhân chạy ở kiểu int trước khi gán. Chuyển thành `(long) n * n` hoặc dùng `Math.multiplyExact` đúng kiểu. |
| `String a = new String("An")` rồi `a == "An"` | `false` | Hai tham chiếu. `a.equals("An")` so nội dung. |
| `Integer x = null` rồi `int y = x` | Lỗi khi unbox | `Map.get` có thể không tìm được đỉnh. Kiểm tra trước khi dùng làm chỉ số. |
| `var xs = new ArrayList<String>()` | Kiểu tĩnh là `ArrayList<String>` | Compiler suy kiểu lúc biên dịch. `var` không tự đổi kiểu khi chương trình chạy. |
| `int[] bac = new int[5]` | Năm số 0, chỉ số 0 đến 4 | Nếu 0 là khoảng cách hợp lệ, hãy dùng dấu riêng như -1 cho đỉnh chưa tới. |
| `final List<String> xs = new ArrayList<>()` | `xs.add("An")` hợp lệ | Không gán lại biến, nội dung danh sách vẫn thay đổi. |
| `List.of("An")` rồi gọi `add` | `UnsupportedOperationException` | Chọn danh sách sửa được khi thuật toán cần thêm phần tử. |

Java có tám kiểu nguyên thủy. `byte`, `short`, `int`, `long` lần lượt dùng 8, 16, 32 và 64 bit có dấu. `float` và `double` có sai số biểu diễn. `boolean` biểu diễn đúng hoặc sai. `char` là một đơn vị mã UTF-16. Một ký tự người dùng nhìn thấy có thể gồm nhiều đơn vị. Số byte UTF-8 lại là một đại lượng khác. Thử `"Bình".length()` và `"Bình".getBytes(StandardCharsets.UTF_8).length` với chữ ì dựng sẵn. Kết quả là 4 và 5. Ở chương 16, chữ ì chiếm hai byte `c3 ac`.

### 3.3. Điều kiện, vòng lặp và phương thức

- `if` xét điều kiện. `return` kết thúc cả phương thức. `break` thoát vòng lặp hoặc cấu trúc đích. `continue` bỏ phần còn lại của lượt hiện tại. Trong [lambda đọc cạnh](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java), `return` quay ra khỏi lần gọi lambda hiện tại, việc duyệt các cạnh khác tiếp tục.
- `for (Canh e : cacCanh)` duyệt mọi phần tử. Dùng `for (int i = 0; i < n; i++)` khi cần chỉ số. Dùng `while` khi số lượt phụ thuộc dữ liệu, ví dụ hàng đợi BFS.
- **Truyền tham trị** có nghĩa phương thức nhận bản sao của giá trị. Với danh sách, bản sao vẫn trỏ tới cùng danh sách. `xs.add(...)` làm thay đổi nội dung bên gọi có thể thấy. `xs = new ArrayList<>()` chỉ đổi biến cục bộ.
- **Nạp chồng** chọn phương thức theo chữ ký ở lúc biên dịch. **Ghi đè** chọn implementation qua đối tượng thực lúc chạy. Xem các hàm `view` trong [`DatasourceController`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java) và `open` trong [`FileSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/FileSource.java).

**Tự sửa chương trình.** Thêm cạnh An → Bình lần nữa. Kết quả có 5 đỉnh, 5 cạnh, An có 2 cạnh đi nhưng chỉ 1 người hàng xóm khác nhau ở chiều đi. Thử thay danh sách đích bằng `LinkedHashSet`. Nêu thông tin đã bị mất khi dùng set. Sau đó đưa `new Canh("", "Chi")` vào danh sách. Đọc stack trace từ vị trí ném ngoại lệ đến nơi gọi trong `main`.

Đọc thêm [học Java từ nhóm phát triển nền tảng](https://dev.java/learn/) khi cần ôn từng cấu trúc ngôn ngữ.

[↑ Mục lục](#muc-luc) · [Ôn bài 03](#java) · [Chương 04 →](#sau-04)

---

<a id="sau-04"></a>

## Chương 04 · Mô hình đối tượng, kiểu dữ liệu và cách thiết kế API Java

[← Bài 04 từng bước](#oop) · [Mục lục chuyên sâu](#thu-vien)

### 4.1. Từ danh từ trong nghiệp vụ đến lớp và interface

Một **class** mô tả trạng thái và hành vi. Một **instance** có vòng đời cụ thể. Câu “một người có tên và tuổi” có thể biểu diễn bằng một record. Câu “mỗi lần quét giữ con trỏ và phải đóng đúng lúc” phù hợp với một lớp có trạng thái và hợp đồng `AutoCloseable`. Câu “mọi nguồn đều cung cấp dòng kế tiếp” mô tả một interface. Ba quyết định này phản ánh ba nhu cầu khác nhau.

| Câu hỏi thiết kế | Nơi xem | Một lựa chọn có chủ ý |
|---|---|---|
| Ai có thể tạo đối tượng hợp lệ? | [constructor Network](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java) | Chỉ code cùng package khởi tạo trực tiếp. Người dùng khác nhận kết quả qua `Job.load`. |
| Quy tắc nào phải luôn đúng? | [`requireEnds`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) | Đỉnh hai đầu phải tồn tại, nhìn thấy được và đúng nhãn khi nối. |
| Loại nào sẽ cần mở rộng? | [`Source<C>`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/Source.java) | Mỗi nguồn mới cài hợp đồng, trả về reader tương thích. |
| Loại nào hữu hạn và muốn compiler nhắc khi thêm mới? | [`Element`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Element.java) | Hai nhánh Vertex và Edge, phù hợp với `sealed` và `switch` đầy đủ. |
| Việc nào nên ủy quyền? | [constructor Graphs](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java) | Kết hợp dịch vụ đồ thị, schema và quyền bằng composition. |

**Phạm vi truy cập.** `private` dành cho bên trong kiểu khai báo và phạm vi lồng liên quan, không ghi modifier thường là trong package, `protected` còn phục vụ lớp con theo quy tắc của Java, `public` công bố rộng hơn. `vn.graphplatform.query.cypher` là một package khác `vn.graphplatform.query`. Class con theo cây thư mục không tự có quyền truy cập package-private của package cha.

### 4.2. Kiểu dữ liệu, đóng gói và đa hình

| Kiến thức | Đọc ở đâu | Học tới mức nào |
|---|---|---|
| Kiểu nguyên thủy, wrapper, `null` | [`Graph`](../graph-server/src/main/java/vn/graphplatform/catalog/model/Graph.java), [`Job.read`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L106) | Giải thích vì sao `Long id` có thể rỗng trước khi lưu, `long version` luôn có giá trị, `Integer source` phải kiểm tra trước khi đưa vào `int[]`. |
| `record` và bất biến | [`Graph.withNickname`](../graph-server/src/main/java/vn/graphplatform/catalog/model/Graph.java#L33), [`Links`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java) | Tạo đối tượng mới khi đổi tên. Phân biệt tham chiếu `final` với tính bất biến của dữ liệu bên trong. Mảng lấy từ `links.to()` vẫn sửa được. |
| Interface, sealed type, pattern matching | [`Element`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Element.java), [`Vertex`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Vertex.java), [`Edge`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Edge.java), [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) | `Element` giới hạn hai dạng hợp lệ. Thử dự đoán vị trí cần sửa nếu bổ sung dạng thứ ba vào `permits` khi `switch` đang xử lý đủ mọi trường hợp. |
| Phạm vi truy cập | [`Network`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java), [`Thoughts`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/integration/ReasoningFilter.java), [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java) | Vì sao class có thể public nhưng constructor chỉ mở trong package? Ai có quyền tạo một mạng đã đánh số hợp lệ? |
| Enum và `switch` trả giá trị | [`links`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java#L57), [`Direction`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Direction.java), [`value`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L54) | Theo dõi `OUT`, `IN`, `BOTH`. Nhận ra lúc cần `yield`, lúc cần nhánh `null`, lúc compiler có thể kiểm tra tính đầy đủ. |
| Generic và wildcard | [`read`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java#L60), [`addVertex`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java), `fill` (bản cũ, `ai/model/Models.java#L126`) | Tự suy ra kiểu `T` từ lambda. Giải thích vì sao `Map<String, ?>` nhận được nhiều kiểu giá trị và tại sao chuyển JSON thành đối tượng cần truyền `Class<T>` lúc chạy. |
| Ngoại lệ và tài nguyên | [`read`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L61), [`close`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L260), `inTurn` (bản cũ, `ai/model/Models.java#L240`) | Chọn `try-with-resources` cho đối tượng có `close()` và `finally` cho việc hoàn trả quyền sử dụng tài nguyên. Kiểm tra cả nhánh ném lỗi. |
| Thời gian | [`Budget`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java), `Monitor` (bản cũ, `operations/monitor/Monitor.java`), [`value`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L54) | Dùng `System.nanoTime()` để đo khoảng thời gian, phân biệt với ngày giờ ghi vào bản ghi. Tìm nơi chuyển `LocalDateTime` sang mili giây theo UTC. |
| Java NIO và văn bản | [`write`](../graph-server/src/main/java/vn/graphplatform/ingest/load/ErrorFile.java#L60), [`text`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L97) | Dự đoán kích thước UTF-8 của chữ tiếng Việt. Hiểu vì sao `FileChannel.write` nằm trong vòng `while (bytes.hasRemaining())`. |

### 4.3. Hợp đồng bằng nhau, sao chép và ID

`Graph` là record. Đổi nickname tạo bản ghi mới nên hai phiên bản của cùng một graph có thể khác nhau theo `equals`. Khi câu hỏi là “có cùng đồ thị lưu trong SQL không?”, hãy xem ID đã được cấp. Khi câu hỏi là “toàn bộ giá trị có giống nhau không?”, hãy xem các thành phần. Đừng dùng một định nghĩa bằng nhau cho mọi mục đích.

`new ArrayList<>(old)` sao chép cấu trúc danh sách nhưng hai danh sách có thể tham chiếu cùng phần tử. `List.copyOf` bảo vệ thao tác thay đổi cấu trúc, phần tử có thể vẫn sửa được. Với `record Links(int[] start, int[] to, double[] weight)`, sao chép sâu tất cả mảng ở mọi getter sẽ tốn bộ nhớ và thời gian. Phương án hiện tại cần quy ước sử dụng mảng chỉ đọc sau khi dựng. Hãy ghi rõ ai sở hữu và được phép sửa chúng.

### 4.4. SOLID có thể kiểm tra thế nào?

1. **Single responsibility.** Thay quy tắc escape CSV chỉ nên buộc sửa [`CsvWriter`](../graph-server/src/main/java/vn/graphplatform/ingest/format/CsvWriter.java) cùng test tương ứng. Thay SQL đếm số việc thuộc repository.
2. **Open/closed.** [`QueryEngines`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryEngines.java) nhận implementation qua danh sách. Thêm ngôn ngữ vẫn cần cập nhật enum và hợp đồng bên ngoài. Hãy liệt kê điểm mở rộng thực tế thay vì tuyên bố hệ thống hoàn toàn mở rộng tự do.
3. **Liskov substitution.** Mọi reader cần giữ hợp đồng `next`, `position` và `close`. Khi `live=true`, `null` có thể là tạm thời chưa có tin. Bên gọi phải hiểu ngữ nghĩa đó.
4. **Interface segregation.** [`GraphView`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/ReadSession.java) cho đọc, [`GraphEditor`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) bổ sung ghi. Người chỉ cần đọc nên nhận kiểu hẹp nhất đủ dùng.
5. **Dependency inversion.** Bộ điều phối truy vấn biết [`QueryEngine`](../graph-server/src/main/java/vn/graphplatform/query/api/QueryEngine.java). Chi tiết TinkerPop nằm ở lớp triển khai. Dependency injection là kỹ thuật cấp phụ thuộc, còn nguyên tắc này nói về hướng phụ thuộc.

**Bài tự kiểm.** Chọn một lớp bất kỳ và chia các trường thành cấu hình, phụ thuộc dùng chung, trạng thái mỗi yêu cầu và tài nguyên cần đóng. Một `@Service` dùng chung giữ `StringBuilder` của từng câu trả lời sẽ có vấn đề gì? Hai request có thể ghi xen vào nhau. `Models.read` (bản cũ, `ai/model/Models.java#L184`) tạo biến cục bộ riêng cho mỗi lần xử lý.

[↑ Mục lục](#muc-luc) · [Ôn bài 04](#oop) · [Chương 05 →](#sau-05)

---

<a id="sau-05"></a>

## Chương 05 · Collections, generics, lambda, ngoại lệ và I/O

[← Bài 05 từng bước](#collections) · [Mục lục chuyên sâu](#thu-vien)

### 5.1. Chọn cấu trúc bằng thao tác chính

| Cấu trúc | Chi phí điển hình | Câu hỏi trước khi chọn |
|---|---|---|
| `int[]` | Lấy theo chỉ số O(1) | Số đỉnh đã biết chưa? ID đã đánh số liên tiếp chưa? |
| `ArrayList` | Lấy O(1), thêm cuối trung bình khấu hao O(1), chèn đầu O(n) | Cần truy cập ngẫu nhiên hay chủ yếu lấy phần tử đầu? |
| `ArrayDeque` | Thêm, lấy ở hai đầu thường O(1) khấu hao | BFS dùng hàng đợi FIFO, DFS có thể dùng ngăn xếp LIFO. |
| `HashMap`, `HashSet` | Tra cứu kỳ vọng O(1) khi hash phân bố tốt | Key có định nghĩa bằng nhau ổn định không? |
| `TreeMap` | Tìm, thêm, xóa O(log n) | Có cần giữ thứ tự hoặc truy vấn một khoảng khóa? |
| `PriorityQueue` | Xem đỉnh O(1), thêm và lấy ra O(log n) | Cần lấy ứng viên nhỏ nhất, hay toàn bộ danh sách đã sắp xếp? Duyệt iterator không bảo đảm thứ tự ưu tiên. |

### 5.2. Collections — chọn theo quy tắc dữ liệu

- [`HashMap<Object, Integer>`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) biến ID bên ngoài thành số liên tiếp. Mảng `ids` tra ngược. Khi cần lặp qua cả triệu đỉnh, chỉ số nguyên cho phép truy cập thẳng `double[]`. Hãy tính chi phí của việc vẫn giữ cả map và mảng ID.
- [`PriorityQueue` trong WeightedPaths](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) lấy ứng viên có khoảng cách nhỏ nhất. Đọc trường `order` của `Arrival` để hiểu cách chọn ổn định khi có nhiều đường cùng trọng số.
- [`IdentityHashMap<Row, String>`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java) phân biệt hai đối tượng dòng theo danh tính. Hai dòng có nội dung bằng nhau vẫn có thể thuộc hai lần xuất hiện khác nhau.
- [`ConcurrentHashMap.computeIfAbsent`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/integration/ModelFactory.java) dùng lại client theo cấu hình. Tính nguyên tử của một thao tác trên một key có phạm vi hẹp hơn cả chuỗi xóa cấu hình cũ rồi tạo client mới.
- [`List<BitSet> marked`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java) lưu tập đỉnh thỏa từng điều kiện theo số thứ tự. Với 1 triệu vị trí, phần bit thuần cần khoảng 125.000 byte cho một điều kiện, chưa tính phần bao của đối tượng.

**Thí nghiệm đã chạy trên mã hiện tại.** [`Rows.Row`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java#L27) là `record` chứa `byte[]` và tự định nghĩa `compareTo`. Tạo hai khóa cùng nội dung, mỗi khóa có một mảng riêng.

```java
var a = new Rows.Row(Table.OUT, new byte[]{1, 2});
var b = new Rows.Row(Table.OUT, new byte[]{1, 2});
a.compareTo(b);                      // 0
a.equals(b);                         // false
new TreeSet<>(List.of(a, b)).size(); // 1
new HashSet<>(List.of(a, b)).size(); // 2
```

`compareTo` dùng `Arrays.compareUnsigned` để so nội dung. `equals` sinh tự động của record dùng cách so bằng của thành phần mảng, vốn xét danh tính đối tượng. [`replace`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) dùng `TreeMap` nên các khóa cùng bảng, cùng byte có thể khớp nhau khi so dữ liệu cũ và mới. Nếu đổi sang `HashMap`, phải xét lại `equals`, `hashCode` và cách giữ cho mảng khóa không bị sửa. Đây là một ràng buộc thiết kế có thể kiểm chứng bằng unit test.

### 5.3. Hiểu generic bằng giới hạn đọc và ghi

`List<Vertex>` không phải subtype của `List<Element>`. Nếu được phép gán như vậy, người giữ biến thứ hai có thể chèn `Edge` vào danh sách chỉ chứa đỉnh. `List<? extends Element>` phù hợp khi cần đọc phần tử dưới kiểu Element. `List<? super Vertex>` cho phép đưa Vertex vào. Đây là quy tắc PECS, producer extends, consumer super.

```java
static <T> void chep(List<? extends T> nguon, List<? super T> dich) {
    for (T x : nguon) dich.add(x);
}
```

Compiler kiểm tra quan hệ giữa hai tham số. Sau type erasure, một đối tượng `ArrayList` thông thường không lưu từng đối số generic như một kiểu riêng để kiểm tra bằng `instanceof List<Vertex>`. Vì thế có `List<?>`, token `Class<C>` và khi cần kiểu lồng như map offset Kafka, có `TypeReference<Map<Integer,Long>>` trong [KafkaSource](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java).

### 5.4. Lambda, generic và vòng đời của Stream

Đọc chữ ký `<T> T read(Graph graph, Function<GraphView, T> work)` thành lời. Bên lưu trữ mở một phiên đọc, đưa `GraphView` cho hàm bạn cung cấp và trả lại kết quả có kiểu do bạn quyết định.

```java
long count = data.read(graph, view -> view.vertices(Search.all()).count());
List<Object> ids = data.read(graph, view ->
    view.vertices(Search.all()).limit(10).map(Vertex::id).toList());
```

Ở ví dụ đầu `T` là `Long`, Java tự chuyển sang `long` khi gán. Ở ví dụ sau `T` là `List<Object>`. Cả hai đều tính kết quả trong callback. Nếu trả về một `Stream` lười rồi mới duyệt ở bên ngoài, snapshot trong [`GraphStore.read`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L61) đã đóng. Xem thêm [`Job.forEach`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) về cách tự đóng stream.

| Giao diện hàm | Vai trò thật |
|---|---|
| `Function<GraphEditor,T>` | Nhận nơi ghi, trả kết quả khi gọi `Graphs.write`. |
| `Supplier<T>` | Gói công việc để `Models.inTurn` quyết định khi nào được bắt đầu. |
| `Consumer<String>` | Nhận từng đoạn câu trả lời AI. |
| `Predicate<List<Object>>` | Quyết định có tiếp tục nhận dòng ở `Job.match`. |
| `IntConsumer`, `IntToDoubleFunction` | Xử lý chỉ số nguyên trong `each` và `sum`, tránh đóng hộp từng chỉ số. |
| `BiFunction<StoreTransaction,P,T>` | Xử lý một phần việc có giao dịch riêng trong `StoreTransaction.together`. |

**Bài tập.** Viết hai cách đếm số đỉnh theo nhãn bằng vòng lặp và `Collectors.groupingBy`. Thử dữ liệu rỗng, dữ liệu có nhiều đỉnh cùng nhãn và người chỉ được xem một nhãn. Kết quả cần giống nhau, tài nguyên đọc được đóng đúng lúc.

### 5.5. Từ vòng lặp tới pipeline

`di.values().stream().mapToLong(List::size).sum()` gồm nguồn, phép biến đổi trung gian và phép cuối. Viết lại nó thành vòng lặp với một biến cộng dồn. `filter` bỏ bớt phần tử, `map` đổi từng phần tử, `flatMap` trải nhiều tập con, `reduce` kết hợp thành một kết quả. `Stream.toList()` trả danh sách không sửa được. Pipeline chưa có terminal operation có thể chưa hề đọc bản ghi. Stream đã kết thúc không được đem chạy lại.

`Optional.map` biến đổi giá trị có sẵn. `flatMap` phù hợp khi hàm đã trả Optional. `orElse(load())` đánh giá `load()` ngay cả khi có giá trị. `orElseGet(this::load)` đợi đến lúc thiếu mới gọi. Trong luồng truy vấn, sự khác biệt này có thể là một lần mở kho hoặc một truy vấn SQL dư. Xem [quy tắc Stream của Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/stream/package-summary.html).

### 5.6. Ngoại lệ và đường ra khỏi một phương thức

`IOException` là checked exception, bên gọi cần bắt hoặc khai báo. `IllegalArgumentException` thuộc RuntimeException. `Error` phản ánh tình trạng nghiêm trọng của môi trường chạy hoặc VM. Tìm các khối catch cụ thể ở [`ApiErrors`](../graph-server/src/main/java/vn/graphplatform/web/config/ApiErrors.java) và [TaskRunner.run](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java). Đừng học theo kiểu bao mọi đoạn mã trong `catch (Exception)` rồi trả danh sách rỗng. Kết quả rỗng biểu thị truy vấn hợp lệ không có bản ghi, khác với kho không đọc được.

Với `try (A a = ...; B b = ...)`, các tài nguyên được đóng theo thứ tự b rồi a. Nếu thân try ném lỗi và close cũng ném lỗi, có thể kiểm tra `getSuppressed()` trên lỗi chính. [`fail`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) cũng bảo tồn lỗi phụ bằng `addSuppressed`. Khi bọc ngoại lệ, truyền cause để người điều tra biết lớp nào thất bại ban đầu.

### 5.7. Byte, ký tự, buffer và file

`InputStream` đọc byte. `Reader` giải mã byte thành ký tự. `OutputStreamWriter` mã hóa ký tự theo charset. `ByteBuffer` có `capacity`, `position`, `limit`. Thử `allocate(8)`, `putInt(30)`, `flip()`, `getInt()`. Vị trí đi từ 0 tới 4, về 0 với giới hạn 4 rồi tiến tới 4. `clear()` đặt lại con trỏ dùng cho ghi, không bảo đảm xóa hết nội dung cũ. Đọc [vòng ghi FileChannel](../graph-server/src/main/java/vn/graphplatform/ingest/load/ErrorFile.java) và chỉ ra tại sao một lần gọi write có thể chưa ghi đủ buffer.

**Mốc tự kiểm.** Giải thích được vì sao lấy `limit(10)` rồi `toList` trong callback khác với trả nguyên stream ra ngoài. Giải thích được vì sao `Map.of` không phù hợp cho phản hồi có trường chứa giá trị null. Đọc [`view`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java) để thấy cách dự án dùng `LinkedHashMap`.

[↑ Mục lục](#muc-luc) · [Ôn bài 05](#collections) · [Chương 06 →](#sau-06)

---

<a id="sau-06"></a>

## Chương 06 · Luồng, Java Memory Model và vòng đời công việc

[← Bài 06 từng bước](#dong-thoi) · [Mục lục chuyên sâu](#thu-vien)

Một process JVM chạy nhiều thread. **Đồng thời** nghĩa là nhiều việc có thể đang dang dở trong cùng giai đoạn. **Song song** nghĩa là nhiều việc thực sự được thực thi cùng lúc. Một luồng ảo chờ mạng có thể nhường khả năng thực thi cho việc khác. Khi một phép tính cần CPU liên tục, tăng số luồng không tạo thêm nhân xử lý. Đọc [Virtual Threads của JDK 25](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html).

### 6.1. Một lỗi đếm có thể nhìn thấy trên giấy

Cho `int x = 7`. Hai worker cùng chạy `x++`. A đọc 7, B đọc 7, A ghi 8, B cũng ghi 8. Kết quả mong muốn là 9. Tách ba thuộc tính khi phân tích.

- **Visibility** nói về việc một luồng quan sát giá trị do luồng khác ghi. Tín hiệu `volatile stopped` phù hợp để worker biết đã có yêu cầu dừng.
- **Atomicity** nói về một thao tác không bị xen ngang theo nghĩa quan sát được. `AtomicInteger.getAndIncrement()` cấp chỉ số riêng. Khi muốn giữ bất biến liên quan cả quota và số đã dùng, khóa cả khối kiểm tra và cập nhật.
- **Ordering** nói về thứ tự có thể dựa vào. Một lần nhả monitor tạo quan hệ happens-before với lần lấy monitor đó sau này. Ghi volatile có quan hệ tương ứng với lần đọc tiếp theo trên cùng biến. Hoàn thành công việc qua `Future.get` còn tạo điểm để bên gọi nhìn thấy các ghi của worker. Đọc [JLS chương 17](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html) cùng [quy tắc công bố kết quả của java.util.concurrent](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/package-summary.html).

### 6.2. Phân biệt các công cụ đồng thời

| Công cụ | Nơi dùng | Vấn đề giải quyết |
|---|---|---|
| Virtual thread | [`open`](../graph-server/src/main/java/vn/graphplatform/web/api/EventStream.java#L48), [`search`](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java#L238) | Tách công việc chờ I/O, truyền danh tính khi chuyển luồng. |
| `ThreadPoolExecutor` | [constructor](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java) | Giới hạn số truy vấn trực tiếp chạy đồng thời, hàng đợi tối đa 100. Mặc định 8 worker. Xem nhánh từ chối khi hàng đợi đầy. |
| `ExecutorService`, `Future` | [`share`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) | Luồng gọi tham gia tính, worker phụ lấy phần việc, sau đó chờ hoàn thành và chuyển lỗi về bên gọi. |
| `AtomicInteger` | [`next.getAndIncrement`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) | Mỗi worker nhận chỉ số khác nhau. `volatile int` với `i++` không tạo ra cùng đảm bảo nguyên tử. |
| `volatile boolean` | [`stopped`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java), [`stopped`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java) | Làm tín hiệu dừng nhìn thấy được giữa các luồng. Công việc phải đi qua chỗ kiểm tra thì mới phản ứng. |
| `synchronized` | [`Memory.take`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmMemory.java#L23) | Kiểm tra phần còn lại và cộng số đã dùng trong cùng vùng khóa để hai job không cùng lấy quá hạn mức. |
| `ReentrantReadWriteLock` | [`close`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L213), [`using`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java) | Kho đang được sử dụng giữ khóa đọc. Đóng kho cần khóa ghi độc quyền. |
| `Semaphore` | `inTurn` (bản cũ, `ai/model/Models.java#L240`) | Giới hạn lượt gọi AI, mặc định 8 lượt. Chờ tối đa 20 giây để lấy suất, sau đó hoàn trả trong `finally`. |
| `ScheduledExecutorService` và `SmartLifecycle` | [`start`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) | Một luồng chọn việc từ SQL, nhóm worker giới hạn chạy công việc, Spring điều phối vòng đời. |

### 6.3. Lập kế hoạch song song trước khi viết code

Ví dụ tính `degree[v]` với 1.000.000 đỉnh. Nếu mỗi worker chỉ ghi vào một vùng riêng của mảng và dữ liệu đầu vào không bị sửa, không cần đặt khóa toàn cục quanh từng phép cộng. Vẫn cần chờ tất cả worker kết thúc trước khi đọc kết quả. Khi nhiều worker cùng phát hiện tam giác chứa An, các phép cộng có thể ghi cùng ô, nên [`Triangles`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java) dùng `AtomicLongArray`. Dữ liệu ai đọc, ai ghi quyết định cách đồng bộ.

**Đừng nhầm chờ với hủy.** `future.get(200, MILLISECONDS)` hết hạn chỉ làm lần chờ hiện tại kết thúc bằng ngoại lệ. Công việc có thể vẫn chạy. `cancel(true)` đề nghị ngắt, code cần phản ứng phù hợp. Khi bắt `InterruptedException` mà không truyền lại nó, xem cách [Job.await](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) khôi phục cờ interrupt trước khi ném lỗi khác. Cần hiểu từng thư viện có cho phép ngắt tại thời điểm đó hay không.

**Bài mô phỏng.** Có 8 worker, hàng chờ 100, 120 yêu cầu tới khi chưa việc nào hoàn tất. Giả sử pool ban đầu rỗng, toàn bộ yêu cầu qua cùng [pool trực tiếp](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java). Có tối đa 8 việc đang xử lý, 100 việc chờ, 12 việc bị từ chối. Khi chạy thật, đo thời gian chờ hàng và thời gian xử lý riêng. Một request chậm có thể chưa hề bắt đầu chạy truy vấn.

### 6.4. Ba kiểu sự cố hay nhầm

| Tình huống | Dấu hiệu cần kiểm chứng | Hướng điều tra |
|---|---|---|
| Deadlock | Có vòng chờ tài nguyên | Vẽ khóa A đang giữ và khóa B đang chờ cho từng luồng. |
| Starvation | Một việc liên tục không có cơ hội tiến lên | Kiểm tra pool bị chiếm, hàng đợi và công việc mới luôn được ưu tiên. |
| Công việc không phản ứng với hủy | Trạng thái nghiệp vụ đã hủy nhưng worker còn trong thư viện | Tìm chỗ kiểm tra tín hiệu gần nhất, xem nhiều thread dump theo thời gian. |

**Thực hành có sẵn.** Đọc [`concurrentUpdatesAreNotLost`](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java#L180) và [`opposingLocksAreRetriedInsteadOfHanging`](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java#L197). Ghi lại phần nào đồng bộ bởi Java, phần nào do RocksDB xử lý. Dùng barrier hay latch khi cần tái tạo thứ tự đã biết. Chỉ thêm `sleep` thường làm test chậm mà vẫn phụ thuộc may rủi.

[↑ Mục lục](#muc-luc) · [Ôn bài 06](#dong-thoi) · [Chương 07 →](#sau-07)

---

<a id="sau-07"></a>

## Chương 07 · Spring Framework từ Java thuần tới IoC, bean và AOP

[← Bài 07 từng bước](#spring) · [Mục lục chuyên sâu](#thu-vien)

### 7.1. Trước khi dùng Spring

Giả sử một dịch vụ đếm số dòng. Nếu trong `Dem.soDong()` có `new KafkaSource(...)`, code đếm phải biết cả cách cấu hình và kết nối Kafka. Nếu `Dem` chỉ nhận một `Nguon` qua constructor, ta có thể cấp một nguồn trong bộ nhớ cho test. Đây là **dependency injection** ngay cả khi chưa khởi động Spring.

**Inversion of Control** diễn tả việc chuyển trách nhiệm điều phối, tạo và liên kết đối tượng cho bên ngoài. Spring cung cấp container để quản lý việc này. **BeanDefinition** là mô tả cách tạo bean, còn **bean** là đối tượng do container quản lý. `BeanFactory` là hợp đồng nền tảng. `ApplicationContext` bổ sung khả năng đọc cấu hình, phát sự kiện, truy cập tài nguyên, xử lý thông điệp và tích hợp khác. Xem [IoC Container trong Spring Framework](https://docs.spring.io/spring-framework/reference/core/beans/introduction.html).

### 7.2. Thí nghiệm 1 — Spring không cần khởi động máy chủ

Tạo `src/test/java/vn/graphplatform/lesson/WiringTest.java` trong bản luyện tập của `graph-server`. Đoạn này đã được biên dịch và chạy. Cả ba bài JUnit dùng thư mục con `lesson` vì [`ModuleTest.smallFolders`](../graph-server/src/test/java/vn/graphplatform/architecture/ModuleTest.java#L260) kiểm tra tối đa 15 file Java thường trong mỗi thư mục. Đặt cả ba ngay ở package gốc của test sẽ vượt mức ở bản mã đang học. Cần dependency của dự án. Không cần khởi động Boot hay cài database riêng.

```java
package vn.graphplatform.lesson;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import static org.assertj.core.api.Assertions.assertThat;

class WiringTest {
    interface Nguon { List<String> doc(); }
    record Dem(Nguon nguon) {
        int soDong() { return nguon.doc().size(); }
    }

    static class CauHinh {
        @Bean Nguon nguon() { return () -> List.of("An", "Bình"); }
        @Bean Dem dem(Nguon nguon) { return new Dem(nguon); }
    }

    @Test void soSanh() {
        var thuCong = new Dem(() -> List.of("An", "Bình"));
        try (var ctx = new AnnotationConfigApplicationContext(CauHinh.class)) {
            var spring = ctx.getBean(Dem.class);
            assertThat(spring.soDong()).isEqualTo(2);
            assertThat(spring.soDong()).isEqualTo(thuCong.soDong());
            assertThat(spring.nguon()).isSameAs(ctx.getBean(Nguon.class));
            assertThat(spring).isSameAs(ctx.getBean(Dem.class));
        }
    }
}
```

Chạy `mvn "-Dtest=WiringTest" test`. Đọc bốn assertion. `isEqualTo` so kết quả. `isSameAs` kiểm tra cùng đối tượng. `CauHinh.class` được đăng ký trực tiếp với context. Spring đọc các phương thức `@Bean`, thấy `dem` cần `Nguon` rồi cấp đối tượng do `nguon()` tạo. Lớp cấu hình giản lược ở đây chỉ có phương thức `@Bean`. Ở ứng dụng thật [`SchemaJobs`](../graph-server/src/main/java/vn/graphplatform/graphdata/maintenance/SchemaJob.java) dùng `@Configuration(proxyBeanMethods = false)`.

**Thử ba thay đổi riêng rồi hoàn nguyên.**

1. Bỏ `@Bean` trước `nguon`. Context thiếu dependency khi tạo `dem`. Tìm tên tham số và kiểu gây lỗi trong chuỗi exception.
2. Đổi tên phương thức `nguon()` thành `nguonA()` và thêm một bean `nguonB()` cùng kiểu `Nguon`, giữ tham số `dem(Nguon nguon)` để loại trường hợp khớp tên. Khi chỉ có hai ứng viên đó, quan sát lỗi không xác định được ứng viên. Dùng `@Primary` chọn mặc định, `@Qualifier` chỉ rõ ý định ở điểm tiêm hoặc nhận `List<Nguon>` nếu cần tất cả.
3. Thêm `@Scope("prototype")` cho `dem`. Hai lần xin `Dem` tạo hai instance. Assertion `isSameAs` cuối sẽ sai, kết quả đếm vẫn đúng. Nếu inject một prototype vào singleton lúc khởi tạo singleton, muốn có instance mới cho mỗi lần xử lý cần một cách lấy lại như `ObjectProvider.getObject()`.

### 7.3. Vòng đời bean

```text
Đăng ký định nghĩa → xử lý cấu hình → chọn constructor và giải quyết phụ thuộc
→ tạo instance → cấp các phụ thuộc còn lại → callback khởi tạo
→ bean sẵn sàng, có thể được bọc proxy → sử dụng → dừng và giải phóng
```

Đây là sơ đồ khái niệm. `BeanFactoryPostProcessor` làm việc với metadata định nghĩa, `BeanPostProcessor` có thể can thiệp vào quá trình khởi tạo instance. `@PostConstruct` chạy sau khi tiêm phụ thuộc. Đừng mặc định callback khởi tạo đã đi qua mọi proxy. `SmartLifecycle` cho phép Spring điều phối lúc bắt đầu và dừng tài nguyên dài hạn. `@PreDestroy`, `DisposableBean` hoặc destroy method giải phóng tài nguyên khi context đóng.

| Scope | Có bao nhiêu instance? | Tình huống |
|---|---|---|
| Singleton mặc định | Theo bean definition trong container | `GraphService` dùng chung nhiều request. Trạng thái mutable cần xử lý đồng thời. |
| Prototype | Mỗi lần container được yêu cầu tạo | Phải chú ý bên nhận chịu trách nhiệm dọn tài nguyên sau khi nhận. |
| Request | Mỗi HTTP request trong web context | Dữ liệu gắn với đúng một yêu cầu. |
| Session | Mỗi HTTP session | Dữ liệu đi qua nhiều yêu cầu của cùng phiên. |

Đọc [phạm vi bean](https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html). `new Job(...)` ở [GlobalAlgorithms](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java) là cách tạo đối tượng Java trực tiếp cho từng lần chạy. Nó có `close()` do code gọi. Không có bean prototype nào ở bước này.

### 7.4. AOP và proxy

AOP giúp đặt xử lý chung quanh một lời gọi. **Target** là đối tượng đích. **Proxy** là đối tượng trung gian mà bên gọi nhận. **Advice** là xử lý bổ sung. **Pointcut** mô tả các lời gọi được nhắm đến. Một proxy có thể dùng JDK dynamic proxy dựa trên interface hoặc proxy tạo lớp con. Khi dùng lớp con, các phương thức private và final không thể được ghi đè để chặn theo cách đó.

```text
Controller → proxy giao dịch → GraphService.create → GraphService.add
                  ↓                   ↓                      ↓
            mở/join SQL          phát sự kiện           gọi nội bộ
            commit/rollback ← trả kết quả hoặc ném lỗi
```

**Điểm nên nhớ về Spring proxy.** Khi gọi service do container quản lý, Spring có thể đặt xử lý giao dịch hoặc phân quyền quanh lời gọi. Nếu tự `new GraphService(...)` trong một unit test, bạn phải tự cung cấp phụ thuộc và không nhận được lớp xử lý giao dịch đó. Trong cùng đối tượng, lời gọi trực tiếp từ một phương thức sang phương thức khác không đi qua proxy lần nữa. Ví dụ [`rename`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java#L155) đã có giao dịch ngoài trước khi gọi `nextVersion`.

Xem [cơ chế proxy của Spring](https://docs.spring.io/spring-framework/reference/core/aop/proxying.html). Một annotation có ý nghĩa nhờ thành phần đọc nó. `@Transactional` gắn với transaction interceptor, `@PreAuthorize` gắn với method security, còn `@Audit` trong dự án được đọc bởi MVC interceptor ở [`AuditLog`](../graph-server/src/main/java/vn/graphplatform/operations/audit/application/AuditLog.java). Không nên gọi tất cả là một loại AOP giống hệt nhau.

[↑ Mục lục](#muc-luc) · [Ôn bài 07](#spring) · [Chương 08 →](#sau-08)

---

<a id="sau-08"></a>

## Chương 08 · Spring Boot khởi động, cấu hình và kết nối các thư viện

[← Bài 08 từng bước](#boot) · [Mục lục chuyên sâu](#thu-vien)

### 8.1. Framework, Boot và hệ sinh thái

| Tầng | Chịu trách nhiệm | Ví dụ |
|---|---|---|
| Java SE và JDK | Ngôn ngữ, JVM, API cơ bản | Thread, Stream, JDBC API, File, Collection |
| Jakarta API | Hợp đồng cho web, validation và vòng đời | `HttpServletRequest`, `@Valid`, `@PreDestroy` |
| Spring Framework | Container, AOP, MVC, transaction, JDBC hỗ trợ | `ApplicationContext`, `DispatcherServlet`, `TransactionTemplate` |
| Spring Boot | Tập hợp dependency, cấu hình tự động có điều kiện, chạy ứng dụng, vận hành | `SpringApplication.run`, starter, Actuator |
| Dự án Spring chuyên biệt | Một nhóm nhu cầu | Data, Security, Modulith, AI |
| Driver, engine và thư viện | Thao tác thực tế trên tài nguyên | PostgreSQL JDBC, RocksDB JNI, Lucene, Kafka Clients |

**Starter** gom dependency cần thiết. **Auto-configuration** xem classpath, thuộc tính và các bean hiện có để quyết định đăng ký thêm bean. Ví dụ có thư viện JDBC và cấu hình kết nối, Boot có thể tạo một DataSource. Nếu ứng dụng tự cung cấp bean phù hợp, cấu hình mặc định có điều kiện tương ứng có thể lùi lại. Đọc [cấu hình tự động](https://docs.spring.io/spring-boot/reference/using/auto-configuration.html).

### 8.2. Đọc điểm khởi động trong dự án

[GraphPlatformApplication.java](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java) nằm ở package `vn.graphplatform`. `@SpringBootApplication` kết hợp cấu hình Boot, bật auto-configuration và quét component. Vì sao lớp chính ở package gốc? Những lớp dưới `auth`, `graph`, `task` và `ai` nằm trong vùng quét mặc định. Một lớp đặt ngoài vùng đó cần có cách đăng ký khác.

1. `main` chuyển tham số cho `SpringApplication.run`. Môi trường được chuẩn bị từ cấu hình và profile. Các giá trị như `graph.query.workers` còn chưa phải đối tượng executor.
2. Context đọc định nghĩa bean. Spring Data xử lý repository interface, MVC tìm controller, phần cấu hình điều kiện được xét. Cùng là interface nhưng `GraphRepository` có proxy Spring Data, còn `Source` có implementation dự án tự viết.
3. Hạ tầng SQL và Flyway tạo điều kiện cho service dùng các bảng. Các bean có constructor cần bean khác được tạo theo đồ thị phụ thuộc. Không suy thứ tự khởi động từ vị trí file trong Explorer.
4. Web server nhận HTTP, công việc nền được cấp vòng đời. Xem [listener ApplicationReadyEvent](../graph-server/src/main/java/vn/graphplatform/graphdata/maintenance/SchemaJob.java) và [`start`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java). Hai cơ chế có mốc khác nhau.
5. Khi đóng context, hệ thống cần ngừng nhận việc, dừng worker, đóng reader và cuối cùng giải phóng tài nguyên liên quan. Đối chiếu chương 29 để xem một trường hợp quá thời hạn.

### 8.3. Vòng đời bean và cấu hình

Bắt đầu từ [`GraphPlatformApplication`](../graph-server/src/main/java/vn/graphplatform/GraphPlatformApplication.java). `@SpringBootApplication` là điểm vào, `@ConfigurationPropertiesScan` tìm các lớp nhận cấu hình, `@EnableScheduling` bật xử lý công việc định kỳ. Đọc [`application.properties`](../graph-server/src/main/resources/application.properties) song song với [`application-test.properties`](../graph-server/src/test/resources/application-test.properties).

| Cơ chế | Điểm đặt breakpoint hoặc chỗ đọc | Câu hỏi tự kiểm |
|---|---|---|
| IoC và constructor injection | [constructor của GraphController](../graph-server/src/main/java/vn/graphplatform/catalog/web/GraphController.java) | Ai tạo `GraphService`, `SpaceService` và danh sách `GraphDetail`? Vì sao constructor duy nhất nhận được bean mà không ghi `@Autowired`? |
| Tiêm nhiều implementation | [`QueryEngines`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryEngines.java), [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java) | Spring thu thập các bean theo interface. Code chuyển danh sách sang map để chọn implementation khi nhận yêu cầu. Nếu hai bean đăng ký cùng tên thì điều gì xảy ra? |
| `@Configuration`, `@Bean` | [`chatTokens`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/integration/ModelFactory.java#L62), [`security`](../graph-server/src/main/java/vn/graphplatform/auth/security/SecurityConfig.java#L40) | Phân biệt đối tượng do Spring đăng ký với client do code tự tạo rồi cache theo cấu hình động. |
| Cấu hình có kiểu | [`StoreProperties`](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java), [`QueryLimits`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java), constructor của Models (bản cũ, `ai/model/Models.java#L90`) | Từ `graph.query.direct.time=30s` tới `Duration`, từ `128MB` tới `DataSize`. So sánh cách gom cả nhóm cấu hình với cách nhận một giá trị bằng `@Value`. |
| Cấu hình có điều kiện | `CompatApi` (bản cũ, `compat/CompatApi.java`), `TomcatSetup` (bản cũ, `compat/TomcatSetup.java`) | Khi tắt `graph.compat.enabled`, nhóm controller nào biến mất? Làm sao kiểm tra API chính vẫn hoạt động? |
| Khởi động và tắt | [`start/stop`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java), [`destroy`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java), [`MemoryGuard`](../graph-server/src/main/java/vn/graphplatform/operations/monitor/application/MemoryGuard.java) | So sánh `SmartLifecycle`, `DisposableBean` và `@PostConstruct`/`@PreDestroy`. Xác định ai đóng executor và lúc nào kho được đóng. |

### 8.4. Đọc cấu hình từ phải sang trái

Cấu hình cho phép tham chiếu một biến và đặt giá trị dự phòng.

```properties
server.port=${GRAPH_PORT:8080}
graph.query.workers=8
graph.query.direct.time=30s
graph.store.write-buffer=128MB
graph.task.workers=4
spring.threads.virtual.enabled=true
```

Không có `GRAPH_PORT` thì giá trị trong placeholder là 8080. Một nguồn cấu hình ưu tiên cao hơn có thể đặt trực tiếp `server.port`. Trong các nguồn thông dụng, tham số dòng lệnh ghi đè cấu hình file, và cấu hình profile cụ thể có thể ghi đè cấu hình cơ sở ở cùng vị trí. Test còn có nguồn thuộc tính riêng. Đọc [thứ tự nguồn cấu hình Spring Boot](https://docs.spring.io/spring-boot/reference/features/external-config.html) khi hai giá trị mâu thuẫn.

| Thuộc tính | Nơi nhận | Điều thay đổi |
|---|---|---|
| `graph.task.workers` | [constructor TaskRunner](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) | Số tác vụ đủ điều kiện chạy đồng thời trong pool này. |
| `graph.query.workers` | [`QueryLimits`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java) → [`QueryRunner`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java) | Số truy vấn trực tiếp được xử lý song song. |
| `graph.ai.concurrent` | `Models` (bản cũ, `ai/model/Models.java`) | Số suất semaphore dùng cho AI. |
| `graph.store.sync` | [`StoreProperties`](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java) → [WriteOptions](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java) | Chính sách đồng bộ ghi mặc định của kho. |
| `graph.ui.directory` | [`WebConfig`](../graph-server/src/main/java/vn/graphplatform/web/config/WebConfig.java) | Nơi ứng dụng tìm bản frontend đã build. |

**Bài tập.** Chạy test bằng profile hiện có, đặt breakpoint ở constructor `QueryRunner`. Xem `limits.direct().time()`. Bật báo cáo điều kiện với `mvn "-Dtest=ApiTest#wholeWay" "-Ddebug=true" test` nếu cần kiểm tra auto-configuration. Tìm một cấu hình được áp dụng và một cấu hình bị bỏ qua. Đối chiếu điều kiện thực tế thay vì suy đoán từ tên starter.

[↑ Mục lục](#muc-luc) · [Ôn bài 08](#boot) · [Chương 09 →](#sau-09)

---

<a id="sau-09"></a>

## Chương 09 · Từ React qua HTTP, Servlet và Spring MVC tới JSON

[← Bài 09 từng bước](#mvc) · [Mục lục chuyên sâu](#thu-vien)

<a id="lab-trang"></a>

### 9.1. Thực hành bài 9–10 · DocTrangTest

**Đích cần kiểm tra.** Hai trang phải trả đúng ba ID không thiếu và không lặp. Test tạo riêng một graph, thêm ba dòng SQL đã hoàn thành để tách phần đọc khỏi việc chờ worker. Không cần tự dựng ba việc trong giao diện.

**Nơi đặt.** Trong bản luyện tập của `graph-server`, tạo `src/test/java/vn/graphplatform/task/DocTrangTest.java`. Package task cho phép test truy cập trực tiếp interface `TaskRepository` có phạm vi package. Tool (bản cũ, `compat/Tool.java#L61`) gửi HTTP mô phỏng tới các địa chỉ tương thích ở gốc. Vì thế đường dẫn trong test bắt đầu bằng `/graphspaces`. Đường dẫn ghép từ các annotation ở bài 9 có phần đầu `/api/hugegraph`.

**Vì sao hai đường dẫn đều vào được cùng một phương thức?** Đặt điểm dừng ở `AddressFilter.translate` (bản cũ, `compat/AddressFilter.java#L65`). Với yêu cầu này, bộ lọc nhận đường dẫn ngắn từ `Tool`, ghép thêm `ROOT` và bọc yêu cầu trong `Moved`. Spring MVC nhìn thấy đường dẫn đã có tiền tố và chọn `TasksApi.list`. Thử ghi lại `request.getRequestURI()` trước và sau khi bọc để thấy chính xác phần nào thay đổi.

```java
package vn.graphplatform.task;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.compat.Tool;
import vn.graphplatform.graph.GraphService;
import static org.assertj.core.api.Assertions.assertThat;

@AppTest
class DocTrangTest {
    @Autowired GraphService graphs;
    @Autowired TaskRepository tasks;
    @Autowired Tool tool;

    @Test void docHaiTrang() throws Exception {
        var g = graphs.create("DEFAULT", "hoc" + UUID.randomUUID().toString().substring(0, 8), null, null);
        try {
            long[] ids = new long[3];
            var now = LocalDateTime.now();
            for (int i = 0; i < 3; i++) {
                var task = new Task(null, g.id(), "demo", "vi du " + i,
                    Task.Status.SUCCESS, 100, "{}", "{}", false, "admin", now, now);
                ids[i] = tasks.save(task).id();
            }
            var admin = tool.admin();
            String url = "/graphspaces/DEFAULT/graphs/" + g.name() + "/tasks";
            String page = url + "?status=success&limit=2&page=";
            var first = admin.get(page).ok();
            assertThat(first.get("tasks").size()).isEqualTo(2);
            assertThat(first.at("/tasks/0/id").asLong()).isEqualTo(ids[2]);
            assertThat(first.at("/tasks/1/id").asLong()).isEqualTo(ids[1]);
            assertThat(first.get("page").asString()).isEqualTo(String.valueOf(ids[1]));
            var last = admin.get(page + first.get("page").asString()).ok();
            assertThat(last.get("tasks").size()).isEqualTo(1);
            assertThat(last.at("/tasks/0/id").asLong()).isEqualTo(ids[0]);
            assertThat(last.get("page").isNull()).isTrue();
            assertThat(admin.get(url + "?status=queued").ok().get("tasks").size()).isZero();
            assertThat(admin.get(url + "?status=sai").status()).isEqualTo(400);
        } finally {
            graphs.delete(g);
        }
    }
}
```

**Lệnh chạy.** `mvn "-Dtest=DocTrangTest" test`. Chọn Debug Test ở phương thức `docHaiTrang` nếu muốn dừng tại một dòng bên trong controller.

| Dừng sau dòng chứa | Bạn cần thấy | Nếu khác dự đoán |
|---|---|---|
| Vòng lặp lưu ba lần | Ba ID tăng dần, ghi lại trên giấy | Xem database test và dữ liệu tạo trong graph hiện tại |
| `first = admin.get(page).ok()` | Hai ID cuối theo thứ tự đảo và mốc là ID ở giữa | Xem tham số limit ở list, older và Listing.of |
| `last = admin.get(...)` | ID đầu tiên và page bằng null | Xem toán tử nhỏ hơn trong SQL, xác nhận mốc chính là ID đã hiển thị cuối cùng |
| Hai lần gọi cuối | Trạng thái hợp lệ chưa hỗ trợ cho danh sách rỗng, tên sai cho 400 | Theo hai nhánh của TasksApi.find |

**Cách đọc vòng lặp tạo dữ liệu.** `tasks.save(task)` trả đối tượng đã có ID. Tác vụ đặt sẵn trạng thái SUCCESS nên bộ chọn việc NEW không chạy nó. Dùng tên ngẫu nhiên để tránh trùng graph khác. `finally` yêu cầu xóa graph thử sau cả đường thành công lẫn thất bại. Test này xác nhận đường **đọc**. Muốn xem đường **tạo và chạy thật**, dùng QueriesTest.jobs (bản cũ, `compat/QueriesTest.java#L95`).

[← Quay lại bài 9](#mvc) · [← Quay lại bài 10](#jdbc)

### 9.2. Lần theo một nút bấm thật

Mở [ingest.js](../graph-ui/src/api/graph/ingest.js). Hàm `saveDatasource` chọn `POST` khi tạo và `PUT` kèm ID khi cập nhật. Đường dẫn chứa tên không gian được encode. Trong [request.js](../graph-ui/src/api/http/request.js), Axios có `baseURL` bằng `/api/v1.3`. Ghép lại được đường dẫn ứng với [controller nhận nguồn](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java).

```http
GET /api/v1.3/graphspaces/DEFAULT/datasources?query=ban&page_size=20 HTTP/1.1
Host: 127.0.0.1:8080
Accept: application/json
```

Đây là mẫu minh họa phần định tuyến. Yêu cầu thực cần có phiên hoặc token thích hợp. `GET` biểu diễn hành động đọc. `DEFAULT` nằm trong path và được gắn với `space`. `query` và `page_size` nằm trong query string. `Accept` cho biết phía nhận mong đợi kiểu nội dung nào. `Content-Type` mô tả phần thân được gửi đi, ví dụ JSON hay file dạng byte.

### 9.3. Điều gì xảy ra bên trong?

```text
Kết nối HTTP → servlet container → chuỗi Filter
  → Spring Security → DispatcherServlet → HandlerMapping
  → MVC interceptor → HandlerAdapter → giải quyết tham số
  → controller được kiểm quyền phương thức → service
  → xử lý giá trị trả về → ResponseBodyAdvice → converter → HTTP response
```

`DispatcherServlet` là bộ điều phối trung tâm. Handler mapping chọn đích theo URL và phương thức HTTP. Handler adapter thực hiện việc gọi đúng dạng phương thức, tìm giá trị cho các tham số. `@RequestBody` sử dụng message converter, còn path và query param cần chuyển kiểu. Trong controller `update`, nếu ID không chuyển được thành `long`, lỗi xảy ra trước khi service được gọi. Đọc [DispatcherServlet](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet.html).

| Cơ chế | Nhìn thấy gì? | Ví dụ trên dự án |
|---|---|---|
| Servlet Filter | Request và response ở biên web, có thể kết thúc sớm | [`AccessFilter`](../graph-server/src/main/java/vn/graphplatform/auth/security/AccessFilter.java) |
| MVC HandlerInterceptor | Handler đã chọn và thông tin phương thức | [`AuditLog`](../graph-server/src/main/java/vn/graphplatform/operations/audit/application/AuditLog.java), [`MemoryGuard`](../graph-server/src/main/java/vn/graphplatform/operations/monitor/application/MemoryGuard.java) |
| Proxy phương thức | Lời gọi bean và đối số | `@PreAuthorize`, `@Transactional` |
| Controller advice | Ngoại lệ trong luồng MVC hoặc kết quả chuẩn bị trả | [`ApiErrors`](../graph-server/src/main/java/vn/graphplatform/web/config/ApiErrors.java), [`EnvelopeAdvice`](../graph-server/src/main/java/vn/graphplatform/web/config/EnvelopeAdvice.java) |

Một filter có thể trả lỗi trước khi MVC xử lý. Vì thế [SecurityConfig](../graph-server/src/main/java/vn/graphplatform/auth/security/SecurityConfig.java#L38) có đường ghi lỗi riêng. Tìm điểm chung [`ErrorAnswers`](../graph-server/src/main/java/vn/graphplatform/web/api/ErrorAnswers.java) để xem cách API chính và API tương thích chọn kiểu phản hồi.

### 9.4. MVC, JSON và quy ước API

- `Login` (bản cũ, `auth/login/AuthController.java#L50`) là ví dụ rõ của `@Valid` và `@NotBlank`. Nhiều quy tắc nghiệp vụ khác được kiểm bằng [`Names`](../graph-server/src/main/java/vn/graphplatform/shared/text/Names.java) và `ApiException` (bản cũ, `common/ApiException.java`). Tách kiểm tra dữ liệu đầu vào khỏi kiểm tra cần tra schema, quyền hoặc trạng thái trong kho.
- [`GraphForm`](../graph-server/src/main/java/vn/graphplatform/catalog/web/GraphController.java#L48) là DTO nhận yêu cầu. [`Graph`](../graph-server/src/main/java/vn/graphplatform/catalog/model/Graph.java) là bản ghi ánh xạ SQL. Phần `view` dựng dữ liệu cho client. So sánh xem nội dung thuộc loại nào được phép đi ra API.
- Đọc quy tắc `SNAKE_CASE` trong cấu hình Jackson. Thử phân biệt một thuộc tính của record với một khóa do lập trình viên tự đặt trong `Map`. Xem các đường dẫn JSON thực tế trong [bài kiểm thử API](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java).
- [`handle`](../graph-server/src/main/java/vn/graphplatform/web/config/ApiErrors.java#L27) dùng pattern matching để chuyển ngoại lệ thành HTTP response, chẳng hạn JSON không đọc được thành 400 và trùng khóa thành 409. [`EnvelopeAdvice`](../graph-server/src/main/java/vn/graphplatform/web/config/EnvelopeAdvice.java) bỏ qua chuỗi thuần và giới hạn cách bọc theo đường dẫn API.
- `Interceptors` (bản cũ, `operations/Interceptors.java`) và [`AuditLog`](../graph-server/src/main/java/vn/graphplatform/operations/audit/application/AuditLog.java) cho thấy cách ghi nhật ký thao tác theo `@Audit`. Khi gặp annotation tự viết, luôn tìm cả phần khai báo lẫn code đọc annotation.

### 9.5. Phân loại lỗi và kiểm thử

| Hiện tượng | Nơi nên xem trước | Kỳ vọng trong các ví dụ tương ứng |
|---|---|---|
| Body JSON sai kiểu | Chuyển đổi JSON hoặc quy tắc form | 400 |
| Chưa xác thực ở API yêu cầu đăng nhập | Filter chain | 401 |
| Đã có danh tính nhưng thiếu quyền thao tác | Method security hoặc kiểm tra nghiệp vụ | 403 |
| Tài nguyên yêu cầu không tồn tại | Service hoặc repository | 404 |
| Tên đã tồn tại trong cùng không gian | Kiểm tra trước khi lưu và ràng buộc SQL | 409 |

Mã cụ thể phụ thuộc hợp đồng từng endpoint. Ví dụ khi xem danh sách, có thể lọc bớt thay vì báo lỗi cho từng phần tử. Đọc [kiểm tra 409 trong ApiTest](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java) để thấy cả HTTP status lẫn trường `message` và `data`.

### 9.6. Ba dạng phản hồi

1. JSON thông thường có kết quả được dựng xong rồi trả. `Envelope.ok` thêm khuôn chung cho API chính.
2. [`ExportController`](../graph-server/src/main/java/vn/graphplatform/ingest/export/web/ExportController.java) trả `StreamingResponseBody` để ghi lần lượt vào output stream. Khi header đã gửi, lỗi giữa chừng có thể làm file tải xuống thiếu dữ liệu. Việc mở nguồn trước khi trả kết quả giúp phát hiện một số lỗi sớm.
3. [`EventStream`](../graph-server/src/main/java/vn/graphplatform/web/api/EventStream.java) dùng `SseEmitter` để gửi nhiều thông điệp trong một response còn mở. SSE phù hợp với cập nhật từ server tới client. Xem [xử lý bất đồng bộ của MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html).

**Bài thực hành.** So sánh [`PortTest`](../graph-server/src/test/java/vn/graphplatform/support/PortTest.java), [`ApiTest`](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java) và [`StreamTest`](../graph-server/src/test/java/vn/graphplatform/ai/answer/StreamTest.java). MockMvc thực thi cơ chế MVC mà không mở cổng HTTP thật. Test với cổng ngẫu nhiên có thể kiểm tra thêm hành vi qua kết nối mạng cục bộ. Khi test phản hồi bất đồng bộ, lần gọi đầu có thể mới bắt đầu công việc. Tìm `asyncDispatch` ở [test CSV](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java).

[↑ Mục lục](#muc-luc) · [Ôn bài 09](#mvc) · [Chương 10 →](#sau-10)

---

<a id="sau-10"></a>

## Chương 10 · SQL, JDBC, Spring Data, Flyway và giao dịch

[← Bài 10 từng bước](#jdbc) · [Mục lục chuyên sâu](#thu-vien)

<a id="sql-task"></a>

### 10.1. Đọc V1__nen.sql song song với Task.java

Mở [bảng task trong V1](../graph-server/src/main/resources/db/migration/V1__nen.sql) ở nửa trái màn hình và [record Task](../graph-server/src/main/java/vn/graphplatform/task/model/Task.java) ở nửa phải. Đọc một cột từ trái sang phải rồi tìm nó ở câu lệnh truy vấn. SQL dùng dấu gạch dưới như graph_id. Java dùng camelCase như graphId.

| Câu khai báo SQL | Đọc bằng lời | Dấu hiệu trong Java và JSON |
|---|---|---|
| `id bigint generated by default as identity primary key` | Cột số nguyên lớn, định danh duy nhất của hàng. Database có thể sinh giá trị khi thêm hàng. | `@Id Long id` có thể null trước lần lưu. Sau save, id trở thành số như 42. |
| `graph_id bigint not null` | Mỗi hàng phải có số hiệu đồ thị | `long graphId` được dùng để tách việc của đồ thị này khỏi đồ thị khác |
| `status varchar(16) not null` | Chuỗi bắt buộc, tối đa 16 ký tự | Trong Task dùng enum Status. Trong API tương thích `SUCCESS` đổi thành `success`. |
| `progress int not null` | Số nguyên bắt buộc | Giá trị từ `task.progress()` được đặt vào `task_progress`. |
| `input text` và `result text` | Có thể thiếu dữ liệu. Dữ liệu có thể lớn. | [TaskRepository.COLUMNS](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java) chọn null thay hai trường khi đọc danh sách. Đọc chi tiết có thể lấy lại nội dung. |

**Điểm hay nhầm.** `NOT NULL` bắt buộc có giá trị. `UNIQUE` cấm trùng theo cột hoặc tổ hợp cột đã chỉ định. `PRIMARY KEY` định danh hàng. `REFERENCES` mới là một cách khai báo ràng buộc khóa ngoại. Trong [dòng khai báo graph_id của task](../graph-server/src/main/resources/db/migration/V1__nen.sql) chỉ thấy NOT NULL. Tên cột cho ta biết mối liên hệ nghiệp vụ, riêng dòng này chưa chứng minh database bắt buộc đồ thị phải tồn tại.

Lần ngược `graph_id = 7` của bài 10 sang [bảng graph](../graph-server/src/main/resources/db/migration/V1__nen.sql). Cặp `(space, name)` có ràng buộc duy nhất. Hai đồ thị cùng tên có thể nằm ở hai không gian khác nhau. [Bảng schema_element](../graph-server/src/main/resources/db/migration/V1__nen.sql) giữ định nghĩa, còn các đỉnh riêng như An nằm ở kho đồ thị. Vì thế đừng tìm một bảng SQL có mỗi hàng là một người trong ví dụ này.

**Bài kiểm tra.** Đọc [hai lệnh tạo index](../graph-server/src/main/resources/db/migration/V1__nen.sql). Index nào có hai cột khớp với việc tìm graph 7, lấy ID nhỏ hơn 42? `task_graph(graph_id, id)` có cấu trúc phù hợp. `task_status(status, id)` phục vụ hướng tìm theo trạng thái. Việc hệ quản trị chọn phương án nào phải kiểm tra trên dữ liệu thực bằng kế hoạch truy vấn.

### 10.2. Xác định dữ liệu, quan hệ và chủ sở hữu

Mở [`V5__nhap_du_lieu.sql`](../graph-server/src/main/resources/db/migration/V5__nhap_du_lieu.sql). Một nguồn có thể được nhiều việc nhập sử dụng. Một việc có thể chạy nhiều lần. Tách định nghĩa việc khỏi mỗi lần chạy giúp giữ lịch sử thành công, lỗi và tiến độ riêng.

```text
datasource                      import_job                    import_run
id  ←───────────────────────── datasource_id
                                id  ←─────────────────────── job_id
space + name duy nhất           graph_id + name duy nhất      status, rows_read, ...
```

`datasource.id` là khóa chính. `import_job.datasource_id` là khóa ngoại trỏ tới nguồn. `import_run.job_id` có `ON DELETE CASCADE`. Điều đó mô tả cách xóa hàng liên quan trong SQL. Nó không tự xóa file lỗi, tệp đã upload hay cạnh ở RocksDB. Xem listener và service ở chương 13.

| Migration | Đọc để trả lời câu hỏi |
|---|---|
| [`V1__nen.sql`](../graph-server/src/main/resources/db/migration/V1__nen.sql) | Tài khoản, không gian, metadata đồ thị, schema, hàng đợi và kho chờ dọn nằm đâu? |
| [`V2__truy_van.sql`](../graph-server/src/main/resources/db/migration/V2__truy_van.sql) | Ai sở hữu câu đã lưu và lịch sử? |
| [`V3__thuat_toan.sql`](../graph-server/src/main/resources/db/migration/V3__thuat_toan.sql) | Vì sao cần thay kích thước trường loại ngôn ngữ trong lịch sử? |
| [`V4__quan_tri.sql`](../graph-server/src/main/resources/db/migration/V4__quan_tri.sql) | Vai trò, quyền, token, backup, audit có quan hệ gì? |
| [`V5__nhap_du_lieu.sql`](../graph-server/src/main/resources/db/migration/V5__nhap_du_lieu.sql) | Tách nguồn, công việc và lần chạy ra sao? |
| [`V6__ai.sql`](../graph-server/src/main/resources/db/migration/V6__ai.sql) | Tài liệu, đoạn văn, mô hình và đề xuất được lưu độc lập thế nào? |
| [`V7__tuong_thich.sql`](../graph-server/src/main/resources/db/migration/V7__tuong_thich.sql) | Tương thích giao thức làm thay đổi biểu diễn quyền thế nào? |
| [`V8__tai_khoan_cong_ty.sql`](../graph-server/src/main/resources/db/migration/V8__tai_khoan_cong_ty.sql) | Làm sao liên kết danh tính OIDC với đúng một tài khoản cục bộ? |

**Quy trình học Flyway.** Đọc các phiên bản theo thứ tự, ghi thay đổi schema và ràng buộc. Với database đã dùng chung, nên thêm migration mới cho thay đổi tiếp theo để lịch sử áp dụng nhất quán. Thử hai đường trong môi trường test riêng, tạo từ rỗng và nâng từ phiên bản trước với dữ liệu. Đặc biệt kiểm tra giá trị mặc định của cột mới trên dòng cũ.

### 10.3. JDBC thuần hoạt động ra sao?

Java quy định API. Driver PostgreSQL hoặc H2 thực thi chi tiết giao tiếp. `DataSource` cấp `Connection`, có thể thông qua pool. `PreparedStatement` tách nội dung câu SQL và giá trị tham số. `ResultSet` là con trỏ trước dòng đầu, cần gọi `next()`. Đóng connection lấy từ pool thường trả quyền sử dụng về pool. Câu lệnh dưới đây là **ví dụ trong một phương thức Java** để so với repository.

```java
static long soViec(javax.sql.DataSource db, long id) throws java.sql.SQLException {
    String sql = "select count(*) from import_job where datasource_id = ?";
    try (var cn = db.getConnection(); var ps = cn.prepareStatement(sql)) {
        ps.setLong(1, id);
        try (var rs = ps.executeQuery()) {
            if (!rs.next()) throw new IllegalStateException("Thiếu kết quả COUNT");
            return rs.getLong(1);
        }
    }
}
```

Chỉ số tham số JDBC bắt đầu từ 1. Bind parameter dùng cho giá trị. Tên bảng hay tên cột động cần chọn bằng cơ chế riêng, ví dụ giới hạn trong metadata hợp lệ. Trong Spring, nếu muốn cùng tham gia giao dịch do Spring quản lý, dùng repository, `JdbcClient`, `JdbcTemplate` hoặc cơ chế lấy kết nối nhận biết giao dịch tương ứng. Đừng giả định mọi lời gọi `getConnection()` trực tiếp đều trả đúng connection đang được Spring gắn với transaction.

### 10.4. SQL, Spring Data JDBC và JDBC thuần

| Nhu cầu | Mã nên đọc | Kiến thức chuyển sang dự án khác |
|---|---|---|
| Quản lý metadata nội bộ | [`DatasourceRepository`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/persistence/DatasourceRepository.java), [`GraphRepository`](../graph-server/src/main/java/vn/graphplatform/catalog/persistence/GraphRepository.java), [`V1__nen.sql`](../graph-server/src/main/resources/db/migration/V1__nen.sql), [`V5__nhap_du_lieu.sql`](../graph-server/src/main/resources/db/migration/V5__nhap_du_lieu.sql) | Đọc tên phương thức như một truy vấn, kiểm tra khóa chính, ràng buộc unique, index và sự thay đổi cấu trúc bằng Flyway. |
| Đọc hệ quản trị bên ngoài | [`DatabaseReader`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/DatabaseReader.java), [`DatabaseSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/DatabaseSource.java) | `Connection`, `PreparedStatement`, `ResultSet`, metadata, fetch size, thứ tự đọc và cách tiếp tục từ vị trí cũ. |
| Giành quyền bắt đầu một tác vụ | [`start`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java#L63) | Câu `UPDATE ... WHERE id = :id AND status = 'NEW'` trả số dòng thay đổi. Khi trả 0, bên gọi bỏ qua công việc đó. |
| Xóa nguồn dùng file | [`delete`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java#L182) và [`onFileUnused`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) | Kiểm tra nguồn còn được dùng, xóa metadata bên trong transaction, dọn file qua listener sau commit. `@Scheduled` còn xử lý file tải lên bị bỏ dở. |

### 10.5. Spring Data hiểu tên phương thức thế nào?

`findBySpaceOrderByIdDesc` tách thành hành động tìm, điều kiện bằng trên `space` và sắp xếp ID giảm dần. Chữ ký `Optional<Datasource> findBySpaceAndName` tương ứng kỳ vọng tối đa một kết quả, được hỗ trợ bằng ràng buộc unique. `ListCrudRepository<Datasource,Long>` cho biết loại đối tượng và khóa. Với câu SQL cần kiểm soát trực tiếp, xem `@Query` và `@Modifying` ở [countJobs và forget](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/persistence/DatasourceRepository.java). Đọc [quy tắc query method của Spring Data JDBC](https://docs.spring.io/spring-data/relational/reference/jdbc/query-methods.html).

### 10.6. Giao dịch đi qua proxy như thế nào?

Giả sử controller gọi `graphs.create(...)` trên bean được inject. Proxy kiểm tra có giao dịch phù hợp đang hoạt động hay không, tham gia hoặc mở giao dịch theo chính sách. Service thao tác qua các repository. Khi phương thức trở về bình thường, transaction manager xử lý commit nếu đây là phạm vi sở hữu giao dịch. Khi lỗi đi xuyên qua proxy, quy tắc rollback được áp dụng. Nếu code nuốt ngoại lệ rồi trả thành công, proxy có thể không nhận được tín hiệu lỗi như bạn mong đợi.

| Thuộc tính | Hiểu bằng tình huống | Chú ý |
|---|---|---|
| `REQUIRED` | Lưu graph và bộ đếm schema trong cùng giao dịch nếu có | Phạm vi bên trong đánh dấu rollback-only có thể làm lần commit ngoài thất bại. |
| `REQUIRES_NEW` | Một nghiệp vụ cần commit độc lập | Có thể cần connection thứ hai khi transaction ngoài đang giữ một connection. Xem xét pool và khóa. |
| `NESTED` | Quay lại savepoint bên trong khi transaction manager hỗ trợ | Không biến từng phần thành giao dịch commit độc lập. |
| `readOnly` | Bày tỏ ý định chỉ đọc cho tầng quản lý giao dịch | Khả năng thực thi tùy driver và transaction manager. Quyền đọc đồ thị còn được kiểm ở code. |
| `rollbackFor` | Chỉ định ngoại lệ cần rollback, kể cả checked exception | Mặc định phổ biến là rollback với RuntimeException và Error. Cấu hình có thể thay đổi. |

Đây là kiến thức của framework. Trong repo hãy tìm bằng chứng trước khi nói một phương thức cụ thể dùng propagation nào. Đọc [quy tắc annotation giao dịch](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) và [transaction propagation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html).

### 10.7. Hiểu ACID qua một lần tạo đồ thị

- **Atomicity.** Các dòng SQL thuộc cùng giao dịch được chốt hoặc rollback cùng nhau. Tài nguyên ngoài SQL cần cách xử lý riêng.
- **Consistency.** Trước và sau khi thành công, tên đồ thị trong không gian phải duy nhất và số lượng phải đúng hạn mức. Một phần do constraint, một phần do code kiểm soát.
- **Isolation.** Nếu hai bên đếm cùng lúc rồi cùng thêm, cả hai có thể tưởng còn chỗ. [Khóa hàng space](../graph-server/src/main/java/vn/graphplatform/catalog/persistence/SpaceRepository.java) tuần tự hóa đoạn kiểm tra của những luồng cùng dùng quy ước này.
- **Durability.** Sau khi báo commit, mức bảo đảm lưu bền còn liên quan cấu hình ghi và lớp lưu trữ. Profile test của RocksDB tắt sync để chạy nhanh, vì vậy cần tách thử nghiệm mất điện khỏi test logic.

**Bài mô phỏng hai phiên.** Ở mức Read Committed trên PostgreSQL, hai lệnh SELECT trong cùng một transaction có thể thấy dữ liệu khác nhau nếu phiên khác commit ở giữa. Tại Repeatable Read, các lần đọc thông thường giữ cùng ảnh dữ liệu của transaction theo quy tắc PostgreSQL. Serializable còn có thể từ chối lịch thực thi không thể tuần tự hóa, phía gọi phải biết xử lý lỗi thử lại. Đọc [transaction isolation trong PostgreSQL](https://www.postgresql.org/docs/current/transaction-iso.html). H2 chạy chế độ PostgreSQL hữu ích khi test nhanh, chưa xác nhận mọi chi tiết khóa hay kế hoạch của PostgreSQL.

[↑ Mục lục](#muc-luc) · [Ôn bài 10](#jdbc) · [Chương 11 →](#sau-11)

---

<a id="sau-11"></a>

## Chương 11 · Spring Security, session, token và quyền đến từng nhãn

[← Bài 11 từng bước](#security) · [Mục lục chuyên sâu](#thu-vien)

<a id="lab-quyen"></a>

### 11.1. Thực hành bài 11 · PhamViTest

**Đích cần kiểm tra.** Tính giao của hai tập nhãn, đồng thời giữ nguyên đề nghị ban đầu. Đặt file `src/test/java/vn/graphplatform/compat/auth/rights/PhamViTest.java` trong bản luyện tập của `graph-server`. Record Reach có phạm vi package nên file phải khai báo đúng package như sau.

```java
package vn.graphplatform.compat.auth.rights;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PhamViTest {
    @Test void gioiHanGhiTheoDoc() {
        Reach doc = Reach.of(List.of(
            new Resource(Resource.Type.VERTEX, "người", null),
            new Resource(Resource.Type.VERTEX, "công ty", null)));
        Reach ghi = Reach.of(List.of(
            new Resource(Resource.Type.VERTEX, "người|lương", null)));
        Reach hieuLuc = ghi.within(doc);
        assertThat(hieuLuc.vertices()).isEqualTo(Set.of("người"));
        assertThat(hieuLuc.edges()).isEmpty();
        assertThat(ghi.vertices()).containsExactlyInAnyOrder("người", "lương");
        Reach tatCa = Reach.of(List.of(new Resource(Resource.Type.ALL, "*", null)));
        assertThat(tatCa.vertices()).isNull();
        assertThat(ghi.within(tatCa)).isEqualTo(ghi);
        assertThat(ghi.within(Reach.NONE)).isEqualTo(Reach.NONE);
    }
}
```

Chạy `mvn "-Dtest=PhamViTest" test`. Bài này dùng JUnit và AssertJ, không khởi động Spring. Đặt điểm dừng ở Reach.common (bản cũ, `compat/auth/rights/Reach.java#L37`) rồi quan sát lần gọi với hai tập có phần tử trước. Phương thức còn được gọi cho tập cạnh. Đừng kết luận sai khi đang đứng ở lần gọi thứ hai với hai tập rỗng.

| Lệnh kiểm tra | Lỗi mà câu đó có thể bắt |
|---|---|
| `hieuLuc.vertices()` chỉ còn người | Lấy hợp trong khi cần giao |
| `hieuLuc.edges()` rỗng | Dùng nhầm tập tên loại đỉnh cho cạnh |
| `ghi.vertices()` còn hai tên | Gọi retainAll trực tiếp trên tập đầu vào làm thay đổi dữ liệu của người gọi |
| `tatCa.vertices()` bằng null | Làm mất quy ước dấu sao đại diện mọi loại |
| Hai phép within cuối | Nhầm phạm vi tất cả và phạm vi rỗng |

Ở đây `null` truyền làm đối số cuối của `new Resource(...)` thuộc trường **properties**. Khi đọc `tatCa.vertices()`, null lại biểu diễn **mọi nhãn đỉnh**. Cùng một ký hiệu Java có ý nghĩa tùy trường và hợp đồng của lớp. Phần chuyển dấu sao thành null nằm ở Resource.labels (bản cũ, `compat/auth/rights/Resource.java#L75`).

[← Quay lại bài 11](#security) · [Bài 12 về giao dịch →](#buoi-dau)

### 11.2. Theo danh tính từ lần đăng nhập

Mở `login` (bản cũ, `auth/login/AuthController.java#L57`). Body được ánh xạ sang `Login` rồi kiểm tra. `passwords.check` trả về tài khoản nếu thông tin hợp lệ. Controller gọi `Sessions.open` (bản cũ, `auth/login/Sessions.java#L22`) để ghi stamp vào phiên, đổi ID phiên, tạo `SecurityContext`, đặt `Authentication` rồi lưu context. Đọc `logout` để thấy điểm hủy session và xóa ngữ cảnh. Quan sát [`HttpSessionSecurityContextRepository`](../graph-server/src/main/java/vn/graphplatform/auth/security/SecurityConfig.java) để biết context được nối giữa các request như thế nào.

**Authentication** biểu diễn ai đang gọi. **Authorization** quyết định người đó làm được gì trên một tài nguyên trong ngữ cảnh cụ thể. Trong dự án, chức năng đổi mật khẩu cần loại danh tính phù hợp. Được biết tên người dùng chưa đủ để suy ra được đổi mật khẩu. Đọc [kiến trúc Spring Security trên Servlet](https://docs.spring.io/spring-security/reference/servlet/architecture.html).

### 11.3. Spring Security và danh tính khi đổi luồng

1. **Xác thực** đi qua [`SecurityConfig`](../graph-server/src/main/java/vn/graphplatform/auth/security/SecurityConfig.java) và [`AccessFilter`](../graph-server/src/main/java/vn/graphplatform/auth/security/AccessFilter.java). Theo dõi phiên đăng nhập hoặc API token tới `SecurityContext`. [`CurrentUser`](../graph-server/src/main/java/vn/graphplatform/auth/api/CurrentUser.java) cho biết tại sao một số thao tác yêu cầu phiên đăng nhập bằng mật khẩu.
2. **Quyền tại phương thức** đi qua [`Allow`](../graph-server/src/main/java/vn/graphplatform/auth/api/Allow.java) và `Permissions` (bản cũ, `auth/Permissions.java`). Chẳng hạn `@Allow.SpaceAdmin` chứa `@PreAuthorize("@permissions.admin(#space)")`. Đây là meta-annotation kết hợp Spring Expression Language với bean nghiệp vụ.
3. **Quyền trên từng loại dữ liệu** đi qua [`Graphs`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java), [`GraphView`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/ReadSession.java) và [`mayWrite`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java). Vì thế chỉ đọc nhãn `@Allow.GraphReader` trên API thêm cạnh chưa đủ để biết ai ghi được cạnh nào.
4. **Quyền trong việc nền** đi qua [`carry`](../graph-server/src/main/java/vn/graphplatform/auth/api/CurrentUser.java#L85) khi chuyển công việc sang luồng khác hoặc [`CurrentUser.as`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) khi chạy theo tên người tạo đã lưu trong SQL. Đọc `finally` trong `CurrentUser.with` để hiểu cách khôi phục ngữ cảnh.

**Bài tập.** Lập bảng trường hợp gồm người chưa đăng nhập, người xem, người có quyền sửa một nhãn và quản trị không gian. Với từng người, dự đoán kết quả của xem, sửa, đếm và chạy thuật toán. Đối chiếu [`levels`](../graph-server/src/test/java/vn/graphplatform/auth/PermissionTest.java#L225), [`hidden`](../graph-server/src/test/java/vn/graphplatform/auth/PermissionTest.java#L303), [`writeByLabel`](../graph-server/src/test/java/vn/graphplatform/auth/PermissionTest.java#L408) và [`changesApplyAtOnce`](../graph-server/src/test/java/vn/graphplatform/auth/PermissionTest.java#L494). Phân biệt từ chối toàn bộ yêu cầu với trả danh sách đã lọc theo quyền.

### 11.4. Phân biệt phiên, API token và ngữ cảnh xác thực

| Giá trị | Gắn với | Đọc ở đâu |
|---|---|---|
| Cookie `GRAPH_SESSION` | Phiên của trình duyệt do server quản lý | [`application.properties`](../graph-server/src/main/resources/application.properties), `AuthController` (bản cũ, `auth/login/AuthController.java`) |
| API token | Khả năng đại diện cho chủ token theo logic ứng dụng | [`TokenService`](../graph-server/src/main/java/vn/graphplatform/auth/application/TokenService.java), [`AccessFilter`](../graph-server/src/main/java/vn/graphplatform/auth/security/AccessFilter.java) |
| `SecurityContext` | Ngữ cảnh đang thực hiện công việc | [`with`](../graph-server/src/main/java/vn/graphplatform/auth/api/CurrentUser.java#L97) |

Cú pháp HTTP `Bearer` chưa xác định định dạng nội tại của token. Trong dự án, API token nội bộ và JWT bên ngoài được phân nhánh riêng. Một task có thể được tạo trong request này rồi chạy ở một luồng khác sau khi vai trò đã đổi. Trong [`run`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java), code dùng danh tính người tạo cho việc người dùng và danh tính hệ thống cho việc hệ thống. Hãy viết test đổi quyền sau khi gửi nhưng trước khi chạy.

### 11.5. Đăng nhập công ty và JWT khi bật OIDC

Giả sử hai nhà cung cấp khác nhau đều có tài khoản hiển thị là An. Hệ thống phải biết **An của bên nào** và bản ghi đó liên kết với tài khoản nội bộ nào. Xem [quy tắc định danh của OpenID Connect](https://openid.net/specs/openid-connect-core-1_0.html#ClaimStability) và [cách Spring Security hỗ trợ đăng nhập OAuth 2.0](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html). Trong mã hiện có hai đường tích hợp khác nhau.

1. **Chọn tính năng lúc khởi động.** [`OidcSettings`](../graph-server/src/main/java/vn/graphplatform/auth/application/OidcSettings.java#L19) nhận nhóm `graph.oidc`, mặc định tắt. [`CompanyLogin`](../graph-server/src/main/java/vn/graphplatform/auth/integration/CompanyLogin.java) dùng `@ConditionalOnBooleanProperty`. [`SecurityConfig`](../graph-server/src/main/java/vn/graphplatform/auth/security/SecurityConfig.java#L38) lấy `ObjectProvider<OutsideLogin>` rồi gọi `getIfAvailable()`. Đây là ví dụ thực tế của một dependency tùy chọn trong container.
2. **Người dùng trên trình duyệt.** [`addTo` và `registration`](../graph-server/src/main/java/vn/graphplatform/auth/integration/CompanyLogin.java) cấu hình OAuth2 Login với luồng authorization code và PKCE. Người dùng đăng nhập ở nhà cung cấp, trình duyệt quay lại callback, Spring xử lý giao thức. Khi thành công, ứng dụng đọc `OidcUser`, tìm tài khoản nội bộ và gọi cùng `Sessions.open` như nhánh mật khẩu. Trong trường hợp người dùng đang chủ động liên kết tài khoản, code đi nhánh `identities.link` riêng.
3. **Ứng dụng gọi API.** [`AccessFilter.owner`](../graph-server/src/main/java/vn/graphplatform/auth/security/AccessFilter.java#L94) nhận biết Basic và Bearer. Với Bearer, nếu có tích hợp và chuỗi không thuộc loại token do ứng dụng cấp, nhánh [`CompanyLogin.owner`](../graph-server/src/main/java/vn/graphplatform/auth/integration/CompanyLogin.java#L178) dùng JwtDecoder. Đọc các điều kiện issuer, audience và subject trong cấu hình decoder. Sau đó ứng dụng vẫn cần xác định chủ tài khoản và quyền nội bộ.
4. **Tính nhất quán SQL.** `Identities.known` (bản cũ, `auth/oidc/Identities.java#L36`) tra theo cặp issuer và subject. [Migration V8](../graph-server/src/main/resources/db/migration/V8__tai_khoan_cong_ty.sql) có UNIQUE cho cặp này, UNIQUE riêng cho account_id và khóa ngoại về account. Tên hiển thị trùng không tự liên kết hai người. Tạo tài khoản phụ thuộc chính sách cấu hình. Khi hai yêu cầu đầu tiên cạnh tranh tạo cùng danh tính, xem cách mã xử lý lỗi ràng buộc rồi truy vấn lại.

**Bài vẽ trình tự.** Chia giấy thành bốn cột trình duyệt, ứng dụng, nhà cung cấp danh tính và SQL. Dùng hai màu cho đăng nhập và liên kết tài khoản. Đánh dấu nơi xuất hiện phiên cục bộ, ai ghi hàng liên kết và ở đâu kiểm tra quyền xem nhãn. Đối chiếu tình huống có danh tính hợp lệ nhưng chưa được cấp quyền graph. Đọc thêm [tình huống đăng nhập lần đầu](../graph-server/src/test/java/vn/graphplatform/auth/integration/CompanyLoginTest.java) với [máy chủ danh tính mô phỏng](../graph-server/src/test/java/vn/graphplatform/auth/integration/IdentityServer.java) và [tình huống dịch vụ không phản hồi](../graph-server/src/test/java/vn/graphplatform/auth/integration/UnreachableTest.java). Phần này phân tích mã, chưa thử với nhà cung cấp danh tính thật.

**Tự kiểm.** Nếu người gọi chỉ xem nhãn A, các đường đi qua nhãn B bị ẩn có được đóng góp vào số lượng, thống kê hoặc PageRank hay không? Xem [`hidden`](../graph-server/src/test/java/vn/graphplatform/auth/PermissionTest.java#L303) và [`RandomPermissionTest`](../graph-server/src/test/java/vn/graphplatform/query/RandomPermissionTest.java). Đọc [`SystemIdentity`](../graph-server/src/test/java/vn/graphplatform/support/SystemIdentity.java) để phân biệt test gọi service dưới danh nghĩa hệ thống với test HTTP gắn người dùng thật trong kịch bản. Qua được test service ở danh nghĩa hệ thống chưa chứng minh quy tắc phân quyền HTTP.

[↑ Mục lục](#muc-luc) · [Ôn bài 11](#security) · [Chương 12 →](#sau-12)

---

<a id="sau-12"></a>

## Chương 12 · Một yêu cầu tạo đồ thị đi xuyên qua các module

[← Bài 12 từng bước](#buoi-dau) · [Mục lục chuyên sâu](#thu-vien)

Đây là buổi debug tổng hợp khoảng 90 phút. Từ `graph-server`, chạy `mvn "-Dtest=ApiTest#wholeWay" test` hoặc dùng Debug Test tại [`wholeWay`](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java#L189). Bộ dữ liệu trong test này dùng nhãn có khóa chính và tên chứa ký tự đặc biệt. Hãy phân biệt với bộ năm người dùng ID chuỗi tùy chọn ở chương 1.

### 12.1. 15 phút đầu — đoán kết quả trước khi chạy

Đọc [dòng 110–174 của ApiTest](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java). Ghi dự đoán cho bốn yêu cầu rồi mới đọc các lệnh `andExpect`.

| Yêu cầu trong test | Kết quả mong đợi | Điều cần hiểu |
|---|---|---|
| Tạo đồ thị `duong_di` hai lần | Lần hai trả 409 | Đầu vào hợp lệ nhưng trùng tên trong cùng không gian. |
| Tạo đồ thị tên `Viết_Hoa` | 400 | Vi phạm quy tắc đặt tên. |
| Thêm hai đỉnh và một cạnh `quen` | Thống kê 2 đỉnh, 1 cạnh | Một cạnh nghiệp vụ có hai bản ghi theo chiều đi và đến. |
| Xóa cùng cạnh hai lần | Lần hai trả 404 | Trạng thái cuối giống nhau, mã phản hồi có thể khác nhau. |

### 12.2. 30 phút tiếp — theo một yêu cầu tạo đồ thị

`POST /api/v1.3/graphspaces/DEFAULT/graphs/duong_di` với body `{"nickname":"Đường đi","schema":""}`.

1. `Api` (bản cũ, `common/Api.java`) ghép đường dẫn. [`GraphController.create`](../graph-server/src/main/java/vn/graphplatform/catalog/web/GraphController.java#L95) nhận `space`, `graph` từ URL và `GraphForm` từ JSON. Đặt breakpoint để xem ba giá trị.
2. [`@Allow.SpaceAdmin`](../graph-server/src/main/java/vn/graphplatform/auth/api/Allow.java#L44) dùng biểu thức gọi bean `permissions`. Dự đoán phương thức nào sẽ không được thực thi khi người gọi thiếu quyền.
3. [`GraphService.create`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java#L137) mở phạm vi giao dịch SQL qua Spring. Trong [`add`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java#L232), [`lock`](../graph-server/src/main/java/vn/graphplatform/catalog/persistence/SpaceRepository.java#L17) giữ hàng không gian bằng `SELECT … FOR UPDATE`. Sau đó mới kiểm tra tên, đếm đồ thị và kiểm tra hạn mức.
4. [`newStore`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java) đăng ký việc dọn dẹp nếu SQL không commit, rồi tạo kho. [`GraphRepository`](../graph-server/src/main/java/vn/graphplatform/catalog/persistence/GraphRepository.java) lưu metadata. So sánh `id` trước và sau `save`.
5. Sự kiện `GraphCreated` tới [`onCreated`](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java). Theo dõi dòng đếm schema được tạo và nhánh áp dụng mẫu. Lỗi ở listener đồng bộ có thể làm cả giao dịch SQL rollback.
6. Kết quả rời service, controller dựng dữ liệu trả về. [`EnvelopeAdvice`](../graph-server/src/main/java/vn/graphplatform/web/config/EnvelopeAdvice.java) áp dụng khuôn [`Envelope`](../graph-server/src/main/java/vn/graphplatform/web/api/Envelope.java) cho JSON của API chính. Nếu có lỗi, xem [`ApiErrors`](../graph-server/src/main/java/vn/graphplatform/web/config/ApiErrors.java).

**Câu tự kiểm.** Không gian còn một chỗ và hai yêu cầu tạo hai tên khác nhau cùng tới. Ràng buộc `unique(space, name)` có cứu được hạn mức không? Không. Cả hai tên đều hợp lệ. Khóa trên cùng hàng không gian buộc hai lượt kiểm tra số lượng đi lần lượt. Xem [`limit()`](../graph-server/src/test/java/vn/graphplatform/catalog/application/GraphServiceTest.java#L58).

### 12.3. 30 phút tiếp — theo một yêu cầu thêm cạnh

Tại [dòng 159](../graph-server/src/test/java/vn/graphplatform/integration/ApiTest.java), người thứ nhất có ID `1:An/Bình?`, người thứ hai có ID `1:Chi`. Đi theo chuỗi sau.

```text
ElementController.addEdge
  → Graphs.write                  lấy quyền, kiểm tra phiên bản schema và kho
    → GraphStore.write            mở giao dịch RocksDB, có thể thử lại
      → GraphEditor.addEdge       kiểm tra nhãn, quyền ghi và hai đầu cạnh
        → replace → Rows.of       tính chênh lệch các dòng trước và sau
      → GraphEditor.finish        hoàn tất kiểm tra còn lại
    → StoreTransaction.commit     chốt giao dịch
```

Đặt breakpoint ở `addEdge` (bản cũ, `element/ElementController.java#L109`), [`write`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java#L65), [`addEdge`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) và [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java). Mở `rows` sau khi qua `switch`. Tìm `OUT` và `IN`, rồi bước tiếp để thấy `LABEL` và các chỉ mục nếu có. Hỏi vì sao cập nhật thuộc tính phải biết cả giá trị cũ.

### 12.4. 15 phút cuối — tự kể lại

Đóng IDE và vẽ lại hai đường đi. Một đường lưu thông tin đồ thị vào SQL, đường còn lại ghi dữ liệu cạnh vào RocksDB. Kể được ba tình huống lỗi gồm trùng tên, thiếu đỉnh đích và xung đột ghi. Mỗi tình huống cần xác định nơi phát hiện, thứ gì được hoàn tác và người gọi nhận gì.

### 12.5. Vì sao graph phát sự kiện thay vì gọi trực tiếp mọi miền?

Nếu `GraphService` biết tất cả dịch vụ schema, AI, task và nhập liệu, thêm người nghe sẽ kéo theo thay đổi ở graph. [`GraphCreated`](../graph-server/src/main/java/vn/graphplatform/catalog/event/GraphCreated.java) là dữ liệu sự kiện. Người phát phụ thuộc vào hợp đồng đó. Người nghe quyết định công việc thuộc miền mình. Khi cần kết quả tức thì của một thao tác ở tầng dưới, lời gọi service rõ ràng vẫn hữu ích.

### 12.6. Sự kiện và thời điểm thực thi

| Người nghe | Khi nào chạy trong luồng hiện tại | Vì sao chọn như vậy |
|---|---|---|
| [`onCreated`](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java) với `@EventListener` | Đồng bộ trong lúc tạo đồ thị | Nếu áp mẫu thất bại, phần SQL vừa ghi cũng phải được hoàn tác. |
| [`onSubmitted`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) với `@TransactionalEventListener(fallbackExecution = true)` | Khi có giao dịch, báo thức sau commit. Nếu không có giao dịch, listener vẫn được gọi. | Worker cần nhìn thấy hàng tác vụ đã lưu. Việc nặng được giao cho executor. |
| [listener của DocumentService](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentService.java) | `AFTER_COMMIT` | Gỡ dữ liệu của đồ thị khỏi chỉ mục Lucene sau khi giao dịch xóa trong SQL đã chốt. |

Hãy phân biệt ba câu hỏi độc lập. Ai phụ thuộc vào ai? Sự kiện chạy trước hay sau commit? Có chuyển sang luồng khác không? Phát sự kiện Spring tự nó chưa trả lời cả ba câu.

**Bài tập lỗi giữa chừng.** So sánh [`stores`](../graph-server/src/test/java/vn/graphplatform/catalog/application/GraphServiceTest.java#L105), [`rollback`](../graph-server/src/test/java/vn/graphplatform/graphdata/maintenance/SchemaJobsTest.java#L150) và [`queue`](../graph-server/src/test/java/vn/graphplatform/task/application/TaskTest.java#L122). Kẻ bốn cột gồm hàng SQL, thư mục kho, tác vụ và dữ liệu đã commit. Với mỗi lỗi, chỉ ra cột nào tự rollback, cột nào có callback và cột nào còn cần dọn khi khởi động lại. Sự kiện trong bộ nhớ không tự mang lại bảo đảm giao hàng bền vững. Ở đây bảng tác vụ SQL và cơ chế quét lại giúp tìm công việc đã được lưu. Đọc thêm [transaction-bound events](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html) và [kiểm chứng module trong Spring Modulith](https://docs.spring.io/spring-modulith/reference/verification.html).

[↑ Mục lục](#muc-luc) · [Ôn bài 12](#buoi-dau) · [Chương 13 →](#sau-13)

---

<a id="sau-13"></a>

## Chương 13 · Nghiên cứu năm file ingest và tối ưu một API có thật

[← Bài 13 từng bước](#du-lieu) · [Mục lục chuyên sâu](#thu-vien)

**Bài thực hành nên bắt đầu ngay** là [`IngestApiTest.importsAFile()`](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java#L133). Đặt breakpoint theo thứ tự dưới đây. Đây là một ví dụ nhỏ hơn toàn bộ đồ thị và đủ để luyện gần trọn vòng đời một API Spring Boot.

| Thứ tự | Đọc file và phương thức | Kiến thức cốt lõi |
|---|---|---|
| 1 | [`Datasource.java`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/domain/Datasource.java) | `record` mô tả một nguồn đã lưu. `@Id Long id` đại diện khóa SQL, `Source.Type` là enum, `LocalDateTime` lưu thời điểm. Phân biệt đối tượng nghiệp vụ này với `javax.sql.DataSource` dùng cấp kết nối JDBC. |
| 2 | [`DatasourceRepository.java`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/persistence/DatasourceRepository.java) | `ListCrudRepository<Datasource, Long>` ràng buộc kiểu bản ghi và khóa. Spring tạo implementation cho các truy vấn theo tên. `Optional` biểu diễn khả năng không tìm thấy. `@Query` viết SQL trực tiếp, `@Modifying` đánh dấu lệnh sửa dữ liệu. |
| 3 | [`DatasourceController.java`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java) | CRUD, `@PathVariable`, `@RequestBody`, `@RequestParam`, nhận file qua `InputStream`, phân trang, kiểm tra quyền và biểu diễn dữ liệu đầu ra. |
| 4 | [`DatasourceService.java`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) | `create`, `update`, `delete` quản lý giao dịch. `prepare` kiểm tra tên, `configure` chọn kiểu cấu hình, `preview` quản lý vòng đời tài nguyên. |
| 5 | [`ExportController.java`](../graph-server/src/main/java/vn/graphplatform/ingest/export/web/ExportController.java) | `ResponseEntity<StreamingResponseBody>`, callback, chuyển danh tính, chuyển ký tự sang byte UTF-8 và xuất CSV theo từng dòng. |

### 13.1. Vì sao có cả Form, Datasource và view?

- `Form` là điều người dùng gửi đến, gồm tên, loại nguồn, JSON cấu hình và mật khẩu. Riêng cập nhật, `null` nghĩa là giữ mật khẩu, chuỗi rỗng nghĩa là bỏ. Hai giá trị này có ngữ nghĩa khác nhau.
- `Datasource` là dữ liệu được lưu. ID, người tạo, thời gian và phần bí mật được xử lý ở phía server.
- [`view(Datasource)`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java) là dữ liệu trả về. Người gọi nhận `has_password`, `editable` và số việc đang sử dụng nguồn. Cấu hình chỉ xuất hiện với người được sửa. Đây là bài học về hợp đồng API và tách dữ liệu nội bộ khỏi dữ liệu công khai.

**Bài tập.** Thay cách dựng `Map<String,Object>` của một phản hồi trong bản luyện tập bằng `record DatasourceView(...)`. Giữ nguyên các trường JSON, kể cả trường có giá trị `null`. Dùng [`passwords`](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java#L216) và [`permissions`](../graph-server/src/test/java/vn/graphplatform/ingest/job/application/IngestApiTest.java#L302) làm tiêu chí. Kiểm tra thêm các khóa `used_by`, `has_password` và `updated_at`.

### 13.2. Generics, đa hình và Spring DI trong cùng 3 dòng

```java
// Rút gọn từ các vị trí khác nhau trong DatasourceService
private final Map<Type, Source<?>> sources = new EnumMap<>(Type.class);
sources.forEach(source -> this.sources.put(source.type(), source));
C config = json.treeToValue(raw, source.config());
```

Ở dòng thứ hai, `sources` bên trái là **tham số constructor** kiểu `List<Source<?>>`, còn `this.sources` là **field** kiểu `Map`. Dòng cuối nằm trong phương thức generic `<C> configure(Source<C> source, ...)`.

1. [`Source<C>`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/Source.java) quy định cách kiểm tra cấu hình, mở nguồn và trả về [`RowReader`](../graph-server/src/main/java/vn/graphplatform/ingest/format/RowReader.java). `C` là kiểu cấu hình cụ thể. [`GraphSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/GraphSource.java) dùng `GraphSource.Config`, [`KafkaSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) dùng `KafkaSource.Config`.
2. Spring tìm các bean của các lớp triển khai. [Constructor](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) nhận danh sách có nhiều kiểu cấu hình khác nhau, vì vậy cần `Source<?>`. Ký hiệu `?` nghĩa là một kiểu cụ thể chưa biết tại vị trí này. `Source<Object>` lại yêu cầu một nguồn nhận cấu hình kiểu `Object`.
3. [`configure`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) đặt tên `C` cho kiểu của đúng nguồn đang xử lý. `Class<C>` do `source.config()` cung cấp hướng dẫn Jackson chuyển JSON thành đúng lớp tại runtime. Kết quả truyền thẳng cho `source.validate(space, config)`.
4. Khi chạy, `sources.get(type)` chọn hành vi. Đây là **Strategy** kết hợp một bảng đăng ký các implementation. Luyện bằng cách thiết kế một nguồn đọc danh sách dòng trong bộ nhớ cho test. Liệt kê thay đổi cần thiết ở `Type`, cấu hình, reader và nơi đăng ký.

### 13.3. Đọc và xuất dữ liệu lớn với bộ nhớ có giới hạn

Ở [`upload`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java#L110), nội dung yêu cầu được nhận dưới dạng byte. Sau khi lưu file, trình đoán định dạng chỉ đọc tối đa `1 << 16`, tức **65.536 byte đầu**. Ở [`preview`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java), chương trình xem tối đa 100 dòng, giữ thứ tự cột bằng `LinkedHashSet` và trả tối đa 20 dòng mẫu. Một cột chỉ xuất hiện ở dòng 80 vẫn có thể được phát hiện nếu nguồn không khai báo danh sách cột.

Ở [`export`](../graph-server/src/main/java/vn/graphplatform/ingest/export/web/ExportController.java#L28), chương trình mở nguồn sớm để còn báo được lỗi trước khi ghi HTTP body. [`Reader.take`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/GraphSource.java) lấy từng đoạn tối đa **500 phần tử** và ghi nhớ ID cuối. [`line`](../graph-server/src/main/java/vn/graphplatform/ingest/format/CsvWriter.java#L17) ghép cột đúng thứ tự, xử lý dấu phẩy, dấu nháy và xuống dòng. `OutputStreamWriter` chuyển ký tự sang byte. `flush()` đẩy phần còn trong bộ đệm ra ngoài.

**Điều cần suy nghĩ.** Các đợt đọc trong `take()` gọi `graphs.read` riêng. Mỗi đợt có snapshot riêng. Nếu người khác sửa dữ liệu giữa hai đợt, muốn bảo đảm cả file phản ánh cùng một thời điểm thì phải định nghĩa và kiểm thử thêm yêu cầu đó. Xuất CSV và sao lưu có mục tiêu khác nhau.

**Thử nghiệm.** Xuất 501 dòng có chữ Việt, dấu phẩy, nháy kép, một trường nhiều dòng. Nhập lại rồi so giá trị và ID theo từng dòng. Đặc biệt kiểm tra dòng 500 và 501. Đọc [`FormatTest`](../graph-server/src/test/java/vn/graphplatform/ingest/format/FormatTest.java) để thiết kế thêm dữ liệu biên.

**Bài tối ưu SQL có ngay trong code.** [`page`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java#L47) lấy danh sách theo không gian, lọc và cắt trang trong Java. [`view`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/web/DatasourceController.java) gọi `uses`, rồi [`uses`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/application/DatasourceService.java) gọi `countJobs` cho từng nguồn được hiển thị. Trang có 20 nguồn có thể phát sinh 20 lệnh đếm ngoài truy vấn danh sách và các kiểm tra quyền. Đây là mẫu **N+1** có thể nhận ra ngay cả khi dùng JDBC. Bật log SQL trong profile test để đếm thực tế, sau đó thử gom các ID của trang vào một truy vấn `GROUP BY datasource_id`. Giữ giá trị 0 cho nguồn chưa có việc và xử lý trang rỗng.

### 13.4. Một cách kiểm tra truy vấn bằng dữ liệu nhỏ

Giả sử có các nguồn 10, 11, 12. Nguồn 10 có hai việc, nguồn 11 chưa có, nguồn 12 có một. Nếu phía ứng dụng đã lọc đúng quyền và ID của trang, một phương án lấy số lượng là truy vấn sau. Tham số ID dưới đây cố định để dễ đọc. Khi hiện thực, truyền danh sách giá trị bằng bind parameters.

```sql
SELECT d.id, COUNT(j.id) AS used_by
FROM datasource d
LEFT JOIN import_job j ON j.datasource_id = d.id
WHERE d.id IN (10, 11, 12)
GROUP BY d.id
ORDER BY d.id
```

Kết quả mong đợi lần lượt là 2, 0, 1. `LEFT JOIN` giữ nguồn chưa có việc, `COUNT(j.id)` bỏ qua NULL. Nếu đổi sang `COUNT(*)`, hàng ghép trống của 11 sẽ bị đếm thành 1. Nếu chỉ nhóm trên `import_job`, kết quả sẽ thiếu 11, cần lấy mặc định 0 khi ghép về. Tìm index `import_job_datasource` trong migration V5.

**Đo đúng.** Đo cùng tập dữ liệu, cùng người đăng nhập và cùng kích thước trang. Đếm cả số round trip SQL lẫn thời gian. Xem [cách đọc EXPLAIN của PostgreSQL](https://www.postgresql.org/docs/current/using-explain.html) để hiểu estimated rows, actual rows, loops và đường truy cập khi chạy trên database thử nghiệm. Có index không đồng nghĩa planner buộc phải dùng nó.

**Giới hạn của cải tiến.** Gom phép đếm chưa giải quyết việc `list(space)` tải toàn bộ nguồn trước khi cắt trang. Muốn đẩy cả tìm kiếm và phân trang xuống SQL cần giữ cách so chuỗi, thứ tự, tổng số và quyền giống API hiện tại. Tách hai thay đổi để biết mỗi thay đổi mang lại điều gì.

[↑ Mục lục](#muc-luc) · [Ôn bài 13](#du-lieu) · [Chương 14 →](#sau-14)

---

<a id="sau-14"></a>

## Chương 14 · Mô hình property graph, schema và danh tính đỉnh cạnh

[← Bài 14 từng bước](#schema) · [Mục lục chuyên sâu](#thu-vien)

### 14.1. Ba khái niệm schema dễ lẫn

**Schema SQL** là cấu trúc bảng được nâng cấp bằng Flyway. **Schema của đồ thị** do người sử dụng khai báo, quy định loại đỉnh, loại cạnh, thuộc tính và chỉ mục. **Định dạng byte** là quy ước mà [`Codec`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java) và [`ByteWriter`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java) dùng để lưu bản ghi. Thêm một thuộc tính `tuổi` cho nhãn `người` không đồng nghĩa thêm một cột SQL cho từng người.

| Đối tượng | Dữ liệu cần hiểu | Ví dụ xuyên suốt |
|---|---|---|
| [`PropertyKey`](../graph-server/src/main/java/vn/graphplatform/schema/model/PropertyKey.java) | Tên, ID kiểu số, kiểu giá trị, số lượng và quy tắc gộp | `tuổi` thuộc kiểu INT. |
| [`VertexLabel`](../graph-server/src/main/java/vn/graphplatform/schema/model/VertexLabel.java) | Cách tạo ID, khóa chính, danh sách thuộc tính | `người` dùng ID chuỗi tự chọn. |
| [`EdgeLabel`](../graph-server/src/main/java/vn/graphplatform/schema/model/EdgeLabel.java) | Loại nguồn, loại đích, chiều, khóa sắp xếp và quan hệ cha con | `quen` từ người đến người. |
| [`Index`](../graph-server/src/main/java/vn/graphplatform/schema/model/Index.java) | Loại, thứ tự các trường, trạng thái | Có thể thêm RANGE trên tuổi. |
| [`Schema`](../graph-server/src/main/java/vn/graphplatform/schema/model/Schema.java) | Tra cứu theo tên hoặc số hiệu, phiên bản | Cầu nối dữ liệu byte với mô hình có tên. |
| [`SchemaDraft`](../graph-server/src/main/java/vn/graphplatform/schema/domain/SchemaDraft.java) | Kết quả tạm của một lần thay đổi cùng các sự kiện | Kiểm tra nhiều khai báo trước khi ghi. |

### 14.2. Ba dòng khai báo được xử lý thế nào?

```text
schema.propertyKey('tuổi').asInt().create();
schema.vertexLabel('người').useCustomizeStringId().properties('tuổi').create();
schema.edgeLabel('quen').link('người', 'người').create();
```

Đây là ngôn ngữ khai báo mà [`SchemaScript`](../graph-server/src/main/java/vn/graphplatform/schema/script/SchemaScript.java) xử lý. [`check`](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java#L184) dựng draft để kiểm tra. [`run`](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java#L179) thực thi qua `change` trong giao dịch. `change` giữ đồ thị bằng `nextVersion`, đọc các hàng schema trước đó, tạo bản nháp, gọi callback, lưu thay đổi, cập nhật bộ đếm và phát sự kiện. Đặt breakpoint trước và sau `work.accept(draft)` rồi quan sát `before` và `draft.events()`. Nếu thuộc tính chưa được khai báo, hãy tìm lớp phát hiện và test xác nhận không còn cấu trúc dang dở.

### 14.3. ID theo khóa chính và ID tự chọn

`An` trong đồ thị mẫu là ID kiểu chuỗi do người dùng cấp. Với cách `PRIMARY_KEY`, [`primary`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Ids.java#L41) lại ghép số nhãn và giá trị khóa. Nếu số nhãn bằng 1 và trường tên bằng An, ID là `1:An`. Hai cách sẽ cho khóa byte khác nhau. Nhiều trường khóa cần escape dấu phân cách để hai bộ giá trị khác nhau không ghép thành cùng một ID.

[`next`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Ids.java#L29) dùng mốc thời gian, dịch trái 12 bit và `AtomicLong.updateAndGet` để chọn số lớn hơn số vừa cấp trong tiến trình. Mục đích là giữ ID trong miền số nguyên mà phía JavaScript có thể biểu diễn chính xác theo thiết kế hiện tại. Nếu mở rộng ra nhiều tiến trình, một AtomicLong trong JVM không thể tự điều phối ID giữa các máy.

ID cạnh ở [`EdgeId`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/EdgeId.java) gồm nguồn, ID loại cha, ID loại cạnh, danh sách sort key và đích. Nếu một cặp có nhiều giao dịch, có thể phân biệt từng cạnh bằng sort key thuộc schema. Sửa thuộc tính góp phần tạo ID làm thay đổi vị trí khóa. [`change`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) kiểm tra trường hợp đó. Cần xác định rõ thao tác nào là sửa thuộc tính và thao tác nào thay đổi danh tính.

### 14.4. Vì sao phải kiểm tra lại phiên bản?

Giả sử A đọc schema phiên bản 7 và bắt đầu chuẩn bị cập nhật tuổi. B thêm index tuổi, phiên bản thành 8. Nếu A tiếp tục tạo các dòng phụ theo phiên bản 7, bản ghi chính thay đổi mà index mới có thể thiếu. [`write`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java#L65) phối hợp phiên bản schema trong kho với thông tin mới nhất, có thể yêu cầu làm lại. [`of`](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java#L61) đọc phiên bản trước và sau khi đọc các hàng, đồng thời tránh lưu vào cache một bản đọc khi có giao dịch thực đang hoạt động.

[`KnownGraphs`](../graph-server/src/main/java/vn/graphplatform/catalog/application/KnownGraphs.java) có hai số `turn` và `changing`. Lượt đọc A thấy chưa có cache, bắt đầu tải SQL. B thay đổi rồi hoàn tất trong lúc A đang đọc. Nếu A chỉ kiểm tra “hiện có người sửa không”, nó có thể lưu lại bản cũ. So thêm `turn` phát hiện rằng trong khoảng chờ đã có thay đổi. Xem [`KnownGraphsTest`](../graph-server/src/test/java/vn/graphplatform/catalog/application/KnownGraphsTest.java).

**Kiểm tra cuối chương.** Giải thích vì sao cần số hiệu ổn định khi dữ liệu byte chỉ chứa số thuộc tính. Xóa một nhãn rồi tạo lại cùng tên có được mặc nhiên hiểu toàn bộ dữ liệu cũ thuộc nhãn mới không? Đọc [`removeLabels`](../graph-server/src/test/java/vn/graphplatform/graphdata/maintenance/SchemaJobsTest.java#L71) và phần quản lý counter. Phân biệt `schemas.seen` đã xét quyền với `schemas.of` lấy schema đầy đủ cho nội bộ.

[↑ Mục lục](#muc-luc) · [Ôn bài 14](#schema) · [Chương 15 →](#sau-15)

---

<a id="sau-15"></a>

## Chương 15 · Bên trong store, từ Java đến RocksDB và ổ đĩa

[← Bài 15 từng bước](#store) · [Mục lục chuyên sâu](#thu-vien)

### 15.1. Phân công trách nhiệm

RocksDB cung cấp kho key–value có thứ tự và các primitive như lấy theo khóa, quét khoảng, khóa giao dịch, snapshot và checkpoint. Với nó, `An quen Bình` chỉ là các byte. Dự án tự quyết định cấu trúc ID, chiều cạnh, dòng phụ, quy tắc cập nhật, schema hợp lệ, quyền nhìn thấy và cách chạy truy vấn.

```text
Miền nghiệp vụ    GraphService, SchemaService, Graphs
Mô hình đồ thị    GraphView (đọc), GraphEditor (ghi)
Biểu diễn         Stored, Rows, Codec, Plan, LazyProperties
API lưu trữ       GraphStore → SnapshotReader hoặc StoreTransaction → Scan
Ranh giới JNI     RocksJava → TransactionDB, ColumnFamilyHandle, RocksIterator
Tài nguyên        bộ đệm, nhật ký WAL, memtable, file SST, tiến trình nền
```

| Lớp | Ai tạo và ai dùng? | Chỗ cần dừng khi debug |
|---|---|---|
| [`GraphStores`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStores.java) | Bean Spring chia sẻ trong tiến trình, tra kho theo tên ngẫu nhiên | `open` và `createHere` dùng `computeIfAbsent`. `create` rẽ nhánh theo việc có nhật ký chung hay không. |
| [`StoreEngine`](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java) | Do GraphStores tạo, nắm cấu hình tài nguyên native dùng chung | `open` mở TransactionDB, gắn handle từng bảng, chạy phục hồi. |
| [`GraphStore`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java) | Một kho đã mở của một graph vật lý | `read`, `write`, `copyTo`, `close`. |
| [`StoreReader`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreReader.java) | Lớp cha của reader snapshot và transaction | `prefix`, `scan`, `after` và tập cursor chưa đóng. |
| [`SnapshotReader`](../graph-server/src/main/java/vn/graphplatform/store/session/SnapshotReader.java) | Tạo trong một callback đọc | `getSnapshot`, `setSnapshot` và `releaseSnapshot`. |
| [`StoreTransaction`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) | Tạo cho một lần thử ghi | `get`, `share`, `lock`, `put`, `delete`, `commit`, `close`. |
| `Scan` (bản cũ, `store/Scan.java`) | Quản lý ReadOptions, cận trên và iterator native | Lần đầu `seek`, sau đó `next`, kiểm tra trạng thái khi hết. |

### 15.2. Bài học về LSM tree

Hình dung luồng ghi thông thường khi bật WAL. Giao dịch được chốt đưa các thay đổi vào nhật ký phục hồi và cấu trúc có thứ tự trong bộ nhớ gọi là **memtable**. Khi memtable đầy, quá trình **flush** tạo tệp bảng có thứ tự trên đĩa, thường gọi là **SST**. Dần dần có nhiều file và nhiều phiên bản khóa. **Compaction** hợp nhất dữ liệu, có thể bỏ các phiên bản và dấu xóa không còn cần thiết. Từng bước có mục tiêu riêng. Đọc [RocksDB Overview](https://github.com/meta/rocksdb/wiki/RocksDB-Overview).

```text
Ghi → WAL và memtable → flush → SST → compaction → SST được tổ chức lại
Đọc → chọn phiên bản nhìn thấy → tra bộ nhớ và file phù hợp → trả value
```

- **WAL** hỗ trợ phục hồi các cập nhật chưa nằm đầy đủ trong SST. `sync` của write gắn với yêu cầu đồng bộ ghi. `flush` memtable là thao tác khác. Một lần commit không nhất thiết tạo một file SST.
- **Tombstone** ghi nhận khóa đã xóa. Dung lượng đĩa có thể không giảm ngay sau khi người dùng xóa dữ liệu. Phiên bản cũ còn có thể cần cho snapshot.
- **Block cache** giữ các khối hay dùng, giảm đọc từ đĩa. **Bloom filter** có thể loại nhanh file chắc chắn không có khóa cần tìm theo cách dùng thích hợp. Kết quả “có thể có” vẫn cần tra tiếp.
- **Write amplification** là số byte ghi thực so với dữ liệu logic mới. **Read amplification** phản ánh lượng đọc cần để trả kết quả. **Space amplification** xét dung lượng giữ trên đĩa so với dữ liệu sống. Ghi cả OUT và IN đã nhân công việc ở tầng ứng dụng trước khi xét compaction của engine.

### 15.3. Cấu hình thực của dự án

Trong [constructor StoreEngine](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java), tìm từng dòng bên dưới.

| Quyết định | Tác dụng và chi phí |
|---|---|
| `LRUCache` và `WriteBufferManager` | Nhiều kho dùng chung tài nguyên trong một StoreEngine. Kiểm tra cả cache đọc và áp lực bộ đệm ghi. |
| `BloomFilter(10)` và block `16 << 10` | Tham số cho bộ lọc và block 16 KiB. Đọc một khóa nhỏ vẫn có thể liên quan cả block. |
| `LZ4_COMPRESSION` và ZSTD ở tầng đáy | Cân nhắc CPU giải nén, dung lượng và lượng dữ liệu phải đọc. Đo theo tải thật. |
| `setMaxBackgroundJobs(4)` | Cấu hình việc nền RocksDB, khác pool tác vụ nghiệp vụ `graph.task.workers` dù cả hai đang có giá trị 4. |
| `TransactionDBOptions` | Thời gian chờ lấy khóa, lấy từ [`StoreProperties`](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java). |
| `WriteOptions.setSync` | Cấu hình chính mặc định bật, cấu hình test tắt. |

### 15.4. Tám column family nghiệp vụ và một family mặc định

Column family là không gian khóa riêng trong cùng database. Nó cho phép tách các kiểu tra cứu và vẫn thao tác nhiều family qua cơ chế ghi của engine. [`open`](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java) đưa family mặc định vào trước rồi lặp qua enum [`Table`](../graph-server/src/main/java/vn/graphplatform/store/model/Table.java). Vì vậy `handles.get(table.ordinal() + 1)` mới trỏ đúng bảng. Handle đầu tiên dành cho dấu quyết định giao dịch nhiều phần và mốc `FOLLOWED` khi theo nhật ký chung. Xem [Column Families của RocksDB](https://github.com/meta/rocksdb/wiki/Column-Families).

| Family | Khóa được rút gọn để học | Giá trị hoặc ý nghĩa |
|---|---|---|
| `VERTEX` | ID có kiểu | Nội dung đỉnh |
| `OUT` | nguồn, loại cha, loại cạnh, sort key, đích | Nội dung cạnh theo chiều đi |
| `IN` | đích, loại cha, loại cạnh, sort key, nguồn | Cùng nội dung, cho phép đọc ngược |
| `LABEL` | dấu đỉnh/cạnh, số nhãn, khóa chính | Giá trị trống, dùng liệt kê theo nhãn |
| `INDEX` | số chỉ mục, giá trị, thường thêm khóa chủ | UNIQUE lưu khóa chủ ở value |
| `EXPIRY` | thời điểm, loại phần tử, khóa chính | Tìm theo thứ tự hết hạn |
| `OLAP` | dạng dòng, ID lần chạy, thứ tự hoặc ID đỉnh | Header, kết quả theo thứ tự và kết quả theo đỉnh |
| `NOTE` | tên ghi chú | Trạng thái tiến độ như checkpoint của lần nhập |
| Mặc định | tên giao dịch tổng hoặc mốc `FOLLOWED` | Phục hồi các phần đã chuẩn bị hoặc theo dõi vị trí đã áp dụng khi chạy cụm |

**Tự kiểm.** Nếu có 5 đỉnh, 4 cạnh, không có chỉ mục thuộc tính, TTL, ghi chú và kết quả, theo [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) có 5 dòng VERTEX, 4 OUT, 4 IN, 9 LABEL. Đó là **22 cặp khóa–giá trị logic** cho 9 phần tử. Kích thước file và số phiên bản vật lý còn phụ thuộc lịch sử ghi.

[↑ Mục lục](#muc-luc) · [Ôn bài 15](#store) · [Chương 16 →](#sau-16)

---

<a id="sau-16"></a>

## Chương 16 · Đọc một khóa hex và tự giải mã cạnh An → Bình

[← Bài 16 từng bước](#byte) · [Mục lục chuyên sâu](#thu-vien)

### 16.1. Bốn thao tác nhỏ cấu thành khóa

[`ByteWriter`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L15) có `raw` nối byte đã có, `number` ghi ID schema hoặc số lượng không âm vừa miền int bằng bốn byte, `whole` ghi long tám byte có biến đổi để giữ thứ tự, `value` thêm dấu kiểu rồi ghi giá trị. [`ByteReader`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteReader.java) làm chiều ngược lại. Đọc theo đúng hợp đồng rất quan trọng. Nếu gọi `value()` ở vị trí lẽ ra là `number()`, byte đầu của ID có thể bị coi nhầm là dấu kiểu.

### 16.2. Từ một con số đến một khóa RocksDB

[`whole(long)`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L48) đảo bit dấu bằng `value ^ Long.MIN_VALUE` rồi ghi 8 byte. Kết quả dưới đây đã được kiểm tra trực tiếp bằng `HexFormat`.

| Số | Dãy byte viết dưới dạng hex |
|---:|---|
| -1 | `7fffffffffffffff` |
| 0 | `8000000000000000` |
| 1 | `8000000000000001` |

Nhờ vậy, khi so byte không dấu từ trái sang phải, ba giá trị vẫn theo thứ tự số học. Đây là nền tảng để quét chỉ mục theo khoảng. Đọc [`byteOrderIsValueOrder`](../graph-server/src/test/java/vn/graphplatform/store/bytes/BytesTest.java#L53) và [`shorterTextComesFirstEvenInTheMiddleOfAKey`](../graph-server/src/test/java/vn/graphplatform/store/bytes/BytesTest.java#L67). Một bộ mã hóa phục vụ tìm theo khoảng cần cả hai tính chất là đọc lại đúng giá trị và bảo toàn thứ tự trong cùng kiểu.

### 16.3. Khóa đỉnh có chuỗi

`Codec.vertexKey("An")` dùng `value(String)`. Kiểu TEXT có mã 8. Hai ký tự A và n thành `41 6e`. Cuối chuỗi có byte 0. Nếu chuỗi chứa NUL, [`text`](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java#L97) ghi chuỗi escape `00 ff`. Cách đọc phải xử lý cả ký tự đó và mốc kết thúc.

```text
An     → 08 41 6e 00
Bình   → 08 42 c3 ac 6e 68 00
```

Số `1` kiểu Integer có dấu kiểu `03`. Số `1L` kiểu Long có dấu `04`. Chuỗi `"1"` có dấu `08`. Chúng tạo ra các khóa khác nhau. Khi ứng dụng nhận ID từ URL dưới dạng text, [`parse`](../graph-server/src/main/java/vn/graphplatform/graphdata/model/Ids.java#L54) cần schema để đưa về đúng kiểu trước khi tìm.

### 16.4. Một cạnh, hai vị trí lưu

Giả sử ID loại cha và ID loại cạnh đều bằng 1, không có sort key. Các dấu gạch dưới đây chỉ chia trường cho mắt đọc, không được lưu trong khóa.

```text
OUT  08416e00       | 00000001 | 00000001 | 0842c3ac6e6800
     An               cha        nhãn       Bình

IN   0842c3ac6e6800 | 00000001 | 00000001 | 08416e00
     Bình             cha        nhãn       An
```

[`edgeKey`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java#L181) viết đầu gần, số cha, số nhãn, từng giá trị sort key rồi đầu xa. [`edge`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java#L153) dùng cờ `incoming` dựng lại đúng nguồn và đích. Từ bảng IN của Bình phải thu được cạnh An → Bình. Cách tổ chức khóa khiến truy vấn “ai trỏ tới Bình?” thành một lần quét prefix trong IN. Nếu chỉ có OUT, đích nằm cuối khóa nên không thể dùng cùng mẹo prefix để trả lời hiệu quả.

[`content`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java#L126) ghi cờ hết hạn, có thể kèm thời điểm, số nhãn rồi từng cặp ID thuộc tính và giá trị. Ví dụ một cạnh không có thuộc tính, nhãn 1, không TTL có value `00 00000001`. Một đỉnh nhãn 1, thuộc tính ID 1 kiểu INT giá trị 20 có value minh họa `00 00000001 00000001 03 8000000000000014`. Những ID này là giả định để đọc định dạng, không phải mọi đồ thị đều cấp số 1.

**Giải mã lười.** Khi thuật toán chỉ cần hai đầu cạnh, giải mã toàn bộ thuộc tính lãng phí CPU. [`read`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/LazyProperties.java#L31) trì hoãn thao tác đó tới lần truy cập map. Nó tra số thuộc tính trong schema, đọc giá trị, bổ sung mặc định rồi lưu bản đồ không cho sửa. So chi phí giữa truy vấn chỉ lấy đường đi và truy vấn cần toàn bộ thuộc tính.

### 16.5. Thí nghiệm 2 — đóng đinh định dạng bằng test

Tạo `src/test/java/vn/graphplatform/lesson/ByteLabTest.java` trong bản luyện tập, chạy `mvn "-Dtest=ByteLabTest" test`. Các chuỗi hex dưới đây đã được đối chiếu với mã thật.

```java
package vn.graphplatform.lesson;

import java.util.*;
import org.junit.jupiter.api.Test;
import vn.graphplatform.store.*;
import vn.graphplatform.element.model.EdgeId;
import vn.graphplatform.element.storage.Codec;
import static org.assertj.core.api.Assertions.assertThat;

class ByteLabTest {
    @Test void khoa() {
        var hex = HexFormat.of();
        byte[] an = Codec.vertexKey("An");
        assertThat(hex.formatHex(an)).isEqualTo("08416e00");
        assertThat(Codec.vertexId(an)).isEqualTo("An");
        var id = new EdgeId("An", 1, 1, List.of(), "Bình");
        assertThat(hex.formatHex(Codec.outKey(id)))
            .isEqualTo("08416e0000000001000000010842c3ac6e6800");
        assertThat(hex.formatHex(Codec.indexPrefix(7, List.of(30))))
            .isEqualTo("0000000703800000000000001e");
        assertThat(hex.formatHex(StoreReader.after(hex.parseHex("12ffff"))))
            .isEqualTo("13");
        assertThat(StoreReader.after(hex.parseHex("ffff"))).isNull();
        assertThat(Arrays.compareUnsigned(Codec.vertexKey(1), Codec.vertexKey(1L)))
            .isNegative();
    }
}
```

**Tự giải thích.** `Codec.indexPrefix(7, List.of(30))` có 4 byte số chỉ mục, 1 byte kiểu INT, 8 byte số đã biến đổi, tổng 13 byte. Kiểm tra một test chỉ đọc lại đúng giá trị vẫn chưa đủ. Nếu cả reader lẫn writer cùng đổi theo một quy tắc mới, chúng có thể cùng vượt qua round trip nhưng không đọc đúng kho của phiên bản trước. Các giá trị cố định làm phép thử tương thích.

### 16.6. Biên prefix

[`after`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreReader.java#L176) tăng byte ngoài cùng bên phải chưa bằng FF, bỏ phần đuôi FF. Với `12 FF FF`, cận trên là `13`. Nếu tăng từng byte mà không bỏ đuôi, rất dễ chọn nhầm khoảng. Với prefix toàn FF hoặc prefix rỗng, kết quả null biểu diễn quét tới cuối. Ví dụ prefix `08 41 6e 00` có cận trên `08 41 6e 01`.

`next` (bản cũ, `store/Scan.java#L31`) gọi seek ở lượt đầu rồi dịch iterator ở các lượt sau. Cận dưới được tính vào, cận trên bị loại ra. Khi iterator hết, code còn kiểm tra status để phân biệt đã hết thật với lỗi. Đọc thêm [Iterator của RocksDB](https://github.com/meta/rocksdb/wiki/Iterator). [`batches`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java#L146) lại dùng khóa đầy đủ cuối cùng thêm byte 0 để sang khóa lớn hơn nó. Làm vậy vẫn giữ các khóa dài hơn có cùng tiền tố. `after(prefix)` thì bỏ qua toàn bộ nhóm. Hai phép đó giải quyết hai yêu cầu khác nhau.

[↑ Mục lục](#muc-luc) · [Ôn bài 16](#byte) · [Chương 17 →](#sau-17)

---

<a id="sau-17"></a>

## Chương 17 · Tự thiết kế chỉ mục, chọn khoảng quét và xây lại khi đang ghi

[← Bài 17 từng bước](#chi-muc) · [Mục lục chuyên sâu](#thu-vien)

### 17.1. Thay một thuộc tính, những byte nào phải đổi?

Hãy giả sử có thêm chỉ mục RANGE số 7 trên `tuổi`. Đổi An từ 20 sang 21. Ký hiệu `P(20)` là `Codec.indexPrefix(7, List.of(20))`, `K` là khóa đỉnh An. Dấu `||` biểu thị ghép hai dãy byte. Đây là tình huống mở rộng bộ dữ liệu chương 1. Bài test chương 19 giữ nguyên tuổi 20 và chưa tạo chỉ mục này.

| Bảng | Trước | Sau | Việc phải làm |
|---|---|---|---|
| VERTEX | K → nội dung có 20 | K → nội dung có 21 | Ghi lại value |
| LABEL | Loại người và K | Như cũ | Giữ |
| INDEX | P(20) ‖ K | P(21) ‖ K | Xóa khóa cũ và thêm khóa mới |
| OUT và IN | Bốn cạnh | Như cũ | Thuộc tính tuổi ở đỉnh, các cạnh không cần đổi |

Trong [`Rows.of`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) mỗi phần tử sinh một `TreeMap<Row, byte[]>`. `Row.compareTo` so bảng trước, rồi so byte không dấu. Hai mảng khác đối tượng có cùng nội dung được so như cùng một khóa. [`replace`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) tính các dòng cũ và mới, bỏ dòng thừa, ghi phần thay đổi. Khi debug, mở khóa cùng nội dung ở cả hai phía và xem việc so sánh value. Nếu luôn thêm mới mà quên xóa, tìm theo tuổi cũ sẽ tốn công đọc đỉnh và chỉ mục phình dần. Với UNIQUE, khóa cũ còn có thể ngăn người khác sử dụng giá trị hợp lệ.

### 17.2. Mỗi dạng chỉ mục giải một loại câu hỏi

| Loại | Cách biểu diễn và khai thác | Dữ liệu biên nên thử |
|---|---|---|
| UNIQUE | Khóa là bộ giá trị, value là khóa chủ. Có thể tìm bằng đủ các trường. | Bỏ qua bộ có null. Hai giao dịch cùng xin một email. |
| SECONDARY | Giá trị rồi đến chủ. Nhiều chủ dùng cùng giá trị. | Điều kiện bằng trên các trường liên tiếp từ đầu, `IN` trên trường đầu. |
| RANGE | Phần có thứ tự cho phép tìm cận trên và dưới. | Tuổi bằng đúng cận, tuổi âm trong ví dụ số tổng quát. |
| SHARD | Trong bộ lập kế hoạch hiện tại dùng chung nhánh với RANGE. | Kiểm tra trường bằng đứng trước trường khoảng. Tên này tự nó chưa cho biết có máy chủ phân tán. |
| SEARCH | [`Words`](../graph-server/src/main/java/vn/graphplatform/shared/text/WordTokenizer.java) tách văn bản, mỗi từ tạo khóa đi kèm chủ. | Cụm nhiều từ, nhiều chủ có chung từ dài nhất. |

Xem [nhánh ghi của năm loại](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) và `owner` (bản cũ, `element/storage/Plan.java#L40`) để đi chiều ngược. Với trường đầu là collection, đọc kỹ nhánh thêm theo từng phần tử. `indexed` giới hạn chuỗi dài ở 512 đơn vị `char` trong những nhánh dùng nó. Hai chuỗi có cùng phần đầu dễ tạo cùng nhóm ứng viên. UNIQUE đi qua nhánh khác. **Chỉ mục đưa ra tập ứng viên.** Cần đọc dữ liệu gốc, xét toàn bộ điều kiện, thời hạn và quyền của người đọc. Tìm kiếm từ ở đây cũng có cơ chế riêng so với chỉ mục tài liệu Lucene ở chương 28.

### 17.3. Từ biểu thức lọc tới khoảng nửa mở

`between` (bản cũ, `element/storage/Plan.java#L107`) ghép các cận thành `[from, to)`. Có thể có hàng nghìn chủ sau P(30). Nhảy tới `after(P(30))` bỏ qua mọi người tuổi 30. Cộng một vào byte cuối của **một khóa chứa ID** chỉ nhảy qua một phần nhóm.

| Điều kiện | Cận dưới | Cận trên loại trừ |
|---|---|---|
| `30 ≤ tuổi < 40` | P(30) | P(40) |
| `30 < tuổi ≤ 40` | after(P(30)) | after(P(40)) |
| `tuổi = 30` | P(30) | after(P(30)) |
| `tuổi ≥ 30 và tuổi ≥ 35` | P(35) | after(prefix chỉ mục) |

Với bộ `(tỉnh, tuổi)` và `tỉnh = Huế AND tuổi ≥ 30`, cố định Huế trước rồi mới tìm 30 trong nhóm đó. Nếu chỉ biết tuổi, mọi tỉnh đều có thể chứa tuổi 30. Một khoảng ngắn liên tục như trên không còn đủ. Đây là lý do thứ tự trường quan trọng.

`choice` (bản cũ, `element/storage/Plan.java#L62`) cho UNIQUE đủ trường 1.000 điểm. Mỗi trường đầu khớp `EQ` hoặc `CONTAINS` cho 10 điểm ở nhánh thông thường, thêm 5 nếu khai thác được khoảng kế tiếp. `IN` tách nhiều prefix đã loại trùng được 8. SEARCH chọn từ dài nhất được 7. Với ba ứng viên `(tỉnh)`, `(tuổi)` và `(tỉnh, tuổi)` theo ví dụ Huế, lần lượt dự đoán 10, 5, 15 nếu loại chỉ mục thích hợp. Người thắng là chỉ mục ghép. Đây là quy tắc ước lượng. Một tỉnh có 99% dân số vẫn nhận 10 điểm. Để đánh giá, đo số dòng quét, số lần đọc chủ và số kết quả được giữ.

### 17.4. Xây online và tranh chấp

1. Khi trạng thái là `CREATING`, [`buildIndex`](../graph-server/src/main/java/vn/graphplatform/graphdata/maintenance/SchemaJob.java) dọn phần xây dở, đi theo LABEL và xử lý từng lô. Luồng ghi mới cũng duy trì các dòng của chỉ mục đang xây.
2. `Plan.of` (bản cũ, `element/storage/Plan.java#L52`) chỉ chọn `CREATED`. Trong lúc xây, phía đọc dùng chỉ mục khác phù hợp hoặc quét LABEL. Dùng một chỉ mục chưa đầy đủ có thể làm mất kết quả.
3. Thành công thì công bố chỉ mục. Lỗi có thể dẫn tới `INVALID`. Khi xóa, trạng thái `DELETING` giúp loại khỏi đường đọc trước khi dọn byte. Theo dõi cả trạng thái schema lẫn task.
4. [`checkUnique`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) khóa khóa UNIQUE cần giành, kể cả lúc chưa có chủ. Nếu hai luồng đều đọc thấy trống rồi cùng ghi, luồng sau có thể chiếm khóa mà hai đỉnh vẫn tồn tại. Kiểm tra cả trường hợp chủ cũ đã hết hạn.

**Thực hành.** Chạy [test tạo UNIQUE trên dữ liệu trùng](../graph-server/src/test/java/vn/graphplatform/graphdata/maintenance/SchemaJobsTest.java), [UNIQUE](../graph-server/src/test/java/vn/graphplatform/graphdata/ElementTest.java), [hết hạn](../graph-server/src/test/java/vn/graphplatform/graphdata/ElementTest.java) và [tìm kiếm](../graph-server/src/test/java/vn/graphplatform/graphdata/ElementTest.java). Tự lập bảng kết quả cho tuổi 29, 30, 39, 40. So tập ID khi có và chưa có RANGE. Đổi 30 thành 40 rồi so lại. Cả hai lần đều phải có cùng tập với cách lọc trực tiếp, dù thứ tự duyệt có thể khác. Đọc tiếp [`RandomOperationsTest`](../graph-server/src/test/java/vn/graphplatform/graphdata/RandomOperationsTest.java#L33) để thấy cách kiểm tra nhiều chuỗi thay đổi thay vì một ví dụ đẹp.

[↑ Mục lục](#muc-luc) · [Ôn bài 17](#chi-muc) · [Chương 18 →](#sau-18)

---

<a id="sau-18"></a>

## Chương 18 · Snapshot, khóa, ghi song song, phục hồi sau sự cố và backup

[← Bài 18 từng bước](#giao-dich-kho) · [Mục lục chuyên sâu](#thu-vien)

### 18.1. Ba phạm vi giao dịch cần phân biệt

| Phạm vi | Cơ chế của dự án | Giới hạn cần nhớ |
|---|---|---|
| Metadata SQL | `@Transactional`, sự kiện đồng bộ, khóa hàng | Rollback SQL không tự xóa thư mục. [`newStore`](../graph-server/src/main/java/vn/graphplatform/catalog/application/GraphService.java) đăng ký callback dọn kho nếu transaction không commit. Xem [`stores`](../graph-server/src/test/java/vn/graphplatform/catalog/application/GraphServiceTest.java#L105). |
| Đỉnh, cạnh và chỉ mục | [`write`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L69), [`StoreTransaction`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) | Gặp xung đột, callback có thể chạy nhiều lần. Nếu callback tăng bộ đếm bên ngoài hay gửi thông báo, hành động đó có thể lặp. |
| Nhiều phần ghi trong RocksDB | [`together`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L142), `prepare`, `decide`, `complete` và `recover` | Các giao dịch con được chuẩn bị trước. Dấu quyết định trong kho giúp xử lý sau sự cố. Cơ chế này thuộc RocksDB của dự án, không bao gồm SQL, Kafka và hệ thống file trong một giao dịch chung. |

Một thao tác API có thể chia nhiều giao dịch. [`removeVertex`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java#L126) xóa cạnh theo đợt khi một đỉnh có quá nhiều cạnh. Người đọc giữa chừng có thể thấy đỉnh vẫn tồn tại nhưng một phần cạnh đã biến mất. Đây là ví dụ cụ thể để thảo luận tính nguyên tử và chi phí giữ khóa.

### 18.2. Ai giữ cái gì trong lúc đọc?

[`read`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L61) giữ khóa đọc về vòng đời kho. `close` cần khóa ghi để chờ người đang dùng xong. [`SnapshotReader`](../graph-server/src/main/java/vn/graphplatform/store/session/SnapshotReader.java) lấy snapshot, tạo tùy chọn đọc và trả lại snapshot khi đóng. [`StoreReader`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreReader.java) quản lý các scan còn mở. `Scan` (bản cũ, `store/Scan.java`) còn phải giải phóng iterator, tùy chọn cùng cận gắn với native memory. Quy tắc lập trình là tiêu thụ dữ liệu trong callback, trả về giá trị đã tách khỏi kho. Trả một Stream chưa đọc cho controller dễ để iterator sống lâu hơn kho.

| Thời điểm | Phiên R | Phiên W | Điều cần dự đoán |
|---|---|---|---|
| t0 | Mở snapshot, đọc An bằng 20 | | 20 |
| t1 | Giữ snapshot | Sửa thành 21 và commit | W hoàn tất |
| t2 | Đọc lại qua đúng R | | R vẫn đọc 20 |
| t3 | Đóng R, mở snapshot mới | | Đọc 21 nếu chưa có ghi khác |

Thử điều phối bằng hai `CountDownLatch` để đảm bảo t1 nằm giữa hai lần đọc. Đặt timeout để test tránh treo. Xem [`GraphStoreTest`](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java#L34). Snapshot lâu giữ lại dữ liệu cũ còn cần cho người đọc. Một snapshot RocksDB cũng không chụp đồng thời các bảng PostgreSQL.

### 18.3. Các khóa có mục tiêu khác nhau

- [`write`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L69) dùng phía **đọc** của khóa `writers` cho các writer thông thường. Chúng có thể cùng chạy. Thay schema qua `useSchema` cần phía ghi. Đây là lớp điều phối ở mức Java.
- [`get`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L94) đọc giá trị. `lock` dùng khóa độc quyền qua get-for-update. `share` yêu cầu khóa chia sẻ. Tình huống “chưa có dòng” vẫn có khóa byte xác định để bảo vệ.
- [`requireEnds`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) giữ hai đầu mút trong khi thêm cạnh. Nhiều tác vụ có thể thêm cạnh chung đầu. Một tác vụ muốn xóa đầu mút phải giải quyết tranh chấp. Dùng [`ElementTest`](../graph-server/src/test/java/vn/graphplatform/graphdata/ElementTest.java#L39) để luyện đọc lịch xen kẽ.
- Khi xung đột, vòng lặp ở kho có giới hạn 10 lần. [`Graphs`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java) còn có vòng xử lý thay đổi schema với giới hạn 20. Đọc điều kiện bắt lỗi ở mỗi tầng. Không suy ra mọi lỗi được thử 200 lần. Callback có thể chạy lại, nên việc gửi email hay gọi dịch vụ tính phí trong callback cần cơ chế chống lặp riêng.

[`attempt`](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java#L129) đánh dấu savepoint trước một thao tác. Với lỗi API được phép bỏ qua, code quay về mốc, xóa thông tin đầu mút đã nhớ để tránh dùng lại kết quả dựa trên phần vừa bị hủy. Lỗi cấm truy cập được ném tiếp. Phân biệt bỏ một bản ghi xấu, rollback cả transaction và hủy cả lần nhập nhiều lô.

### 18.4. Phân tích quá trình ghi nhiều phần trên một máy

Phần sau xét nhánh `target.log() == null` của [`commit`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L172). Khi có nhật ký chung, xem [mục 18.6](#nhat-ky-chung).

[`together`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L142) tạo transaction con cho mỗi phần. Kết quả ghi chưa commit ở con này không làm đầu vào cho con kia. Hai con giành cùng khóa có thể xung đột. Vì vậy, phân lô theo số dòng chưa đảm bảo các khóa độc lập. Hai đỉnh khác ID có thể cùng đòi một email UNIQUE.

```text
Con 0    ghi → prepare("u:0") ─┐                     ┌→ commit 0 ─┐
Con 1    ghi → prepare("u:1") ─┴→ cha ghi dấu u      └→ commit 1 ─┴→ xóa dấu
                                  và commit cha
```

Điểm quyết định là [`decide`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java). Dấu thuộc giao dịch cha. Sau quyết định đó, [`complete`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) chốt các phần đã chuẩn bị rồi dọn dấu. Lúc mở lại, [`recover`](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L301) duyệt các phần đang prepared, lấy phần tên trước dấu hai chấm để tra quyết định.

| Tiến trình dừng ở đâu? | Dấu bền vững quan sát được khi mở lại | Cách phục hồi |
|---|---|---|
| Vừa prepare một hoặc nhiều phần, cha chưa commit | Không | Rollback phần còn prepared |
| Cha vừa chốt, chưa chốt con | Có | Commit tất cả phần còn prepared |
| Một con đã chốt | Có | Commit phần còn lại |
| Các con xong, chưa xóa dấu | Có | Dọn dấu thừa sau khi duyệt |
| Đã xóa dấu và hoàn tất | Không còn phần chờ | Không cần làm lại công việc |

Điều ta vừa suy ra là quyết định phục hồi khi mở lại. Trong [test dừng sau quyết định](../graph-server/src/test/java/vn/graphplatform/store/session/TogetherTest.java), trước khi mở lại chỉ có dòng chính, sau khi mở lại mới có đủ hai phần. Không thể dùng bảo đảm phục hồi để suy ra các phần luôn hiển thị đồng thời cho mọi reader. Đây là giao thức riêng trong một kho. SQL, Kafka và hệ thống file có ranh giới commit riêng. Đọc [`TogetherTest`](../graph-server/src/test/java/vn/graphplatform/store/session/TogetherTest.java#L30), [bản sao trước quyết định](../graph-server/src/test/java/vn/graphplatform/store/session/TogetherTest.java) và [phần chạy tiến trình con](../graph-server/src/test/java/vn/graphplatform/store/session/TogetherTest.java). Phân biệt dừng JVM có chủ đích với sự cố mất nguồn ở ổ đĩa. Xem [Transactions của RocksDB](https://github.com/meta/rocksdb/wiki/Transactions).

### 18.5. Backup khác snapshot ở bài toán nào?

Snapshot cho một người đọc giữ góc nhìn nhất quán trong phiên. [Checkpoint RocksDB](https://github.com/meta/rocksdb/wiki/Checkpoints) tạo bộ file có thể mở lại. [`capture`](../graph-server/src/main/java/vn/graphplatform/operations/backup/application/BackupService.java) cần lưu cả thông tin để hiểu những byte đó như schema và biến của đồ thị. Theo đường [`copyTo`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L87) → kiểm tra manifest → [`adopt`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStores.java#L86) khi nhận kho → [`StoreCleaner`](../graph-server/src/main/java/vn/graphplatform/catalog/application/StoreCleaner.java) dọn phần cũ. Việc sao lưu một đồ thị không bao phủ toàn bộ người dùng, cấu hình AI hay mọi trạng thái bên ngoài.

**Bài phục hồi.** Dùng đồ thị test riêng. Lưu số đỉnh, số cạnh, giá trị tuổi, một kết quả truy vấn có chỉ mục và phiên bản schema. Tạo backup, đổi tuổi, khôi phục ở môi trường thử, mở lại, đo lại cả năm dấu hiệu. Chỉ đếm đỉnh sẽ bỏ sót lỗi giải mã, thiếu chỉ mục và thiếu cạnh vào. Xem [`RestartTest`](../graph-server/src/test/java/vn/graphplatform/integration/RestartTest.java#L41) để hiểu một bài đọc lại sau khi đóng kho.

<a id="nhat-ky-chung"></a>

### 18.6. Khi bật chế độ cụm, bước chốt thay đổi ra sao?

**Bài toán.** Một người sửa tuổi An ở máy đang nhận ghi. Máy khác cần áp dụng cùng thay đổi vào kho của nó. Máy đó biết mình đã áp dụng tới đâu bằng cách nào? Hãy đọc đường đi của một bản ghi đã được sắp thứ tự. Đây là phân tích mã nguồn. Bài tập không yêu cầu bật cụm hoặc thay đổi thư mục dữ liệu.

**Khái niệm.** [ClusterSettings](../graph-server/src/main/java/vn/graphplatform/cluster/config/ClusterSettings.java#L23) nhận `graph.cluster.enabled`, mặc định là `false`. Khi tắt cấu hình cụm, ứng dụng dùng [SingleServer](../graph-server/src/main/java/vn/graphplatform/cluster/single/SingleServer.java). [RaftNode](../graph-server/src/main/java/vn/graphplatform/cluster/raft/RaftNode.java) có điều kiện cho chế độ cụm. Trong mã, Apache Ratis phụ trách phần Raft. Ứng dụng phải chuyển thay đổi thành nội dung nhật ký và áp dụng nội dung ấy vào kho. Một vị trí trong nhật ký cho biết thay đổi đang đứng thứ mấy trong thứ tự chung.

**Ví dụ đầu vào.** Giả sử máy nhận đã áp dụng đến vị trí 90. Các vị trí 91 và 92 tiếp theo lần lượt tương ứng việc cập nhật tuổi và thêm một cạnh. Các số 90, 91, 92 chỉ là vị trí minh họa, khác ID của đỉnh, ID task và tuổi.

**Theo dõi từng bước.**

| Chỗ đọc | Việc diễn ra |
|---|---|
| [StoreTransaction.commit](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L172) | Nếu `target.log()` là `null`, đi đường chốt cục bộ đã học. Nếu có nhật ký chung, gọi `share()` rồi trả về. |
| [StoreTransaction.share](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) | Thu các gói byte của thay đổi, gói thành `Change.Write` rồi chuyển cho nhật ký. Phương thức này không có đối số. Phân biệt với `share(table, key)` dùng khóa chia sẻ. |
| [RaftNode.append](../graph-server/src/main/java/vn/graphplatform/cluster/raft/RaftNode.java#L168) | Kiểm tra trạng thái cho phép ghi và kích thước, tạo yêu cầu ghi cho Ratis. Theo nhánh lỗi kết nối để hiểu vì sao người gọi có thể chưa biết kết quả cuối. |
| [StoreMachine.applyTransaction](../graph-server/src/main/java/vn/graphplatform/cluster/raft/StoreStateMachine.java#L131) | Đọc số thứ tự của mục nhật ký. Chuyển thay đổi cục bộ hoặc nội dung đã giải mã cho `replica.apply`. |
| [GraphStore.follow](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L99) | Trên đường áp dụng các gói, nếu index không lớn hơn followed thì bỏ qua. Với thay đổi mới, ghi vị trí kèm gói cuối rồi cập nhật trường trong bộ nhớ. |

**Đối chiếu mã nguồn.** Trường hợp tận dụng được giao dịch đang mở ở máy gửi có đường riêng trong [StoreTransaction.follow](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java). Trong nhánh này các phần con chốt trước, giao dịch chính chốt kèm FOLLOWED. Khi mở lại, [recover](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java#L301) phân biệt khóa FOLLOWED với các dấu cần dọn. Đây là lý do cần xác định mình đang đọc nhánh cục bộ hay nhánh nhật ký chung trước khi kết luận thứ tự chốt.

**Tự làm và kiểm tra.** Ở riêng phương thức GraphStore.follow, giả sử lần gọi 91 đã hoàn tất và followed đang là 91. Nếu gặp lại 91 rồi nhận 92, lần nào ghi các gói? So sánh `index <= followed` cho thấy 91 bị bỏ qua, 92 được xử lý. Bài phân tích chỉ giải thích điều kiện của phương thức. Muốn đánh giá cụm thật còn phải kiểm tra bầu máy chính, mất kết nối, phục hồi từng máy và sự phối hợp với SQL.

[↑ Mục lục](#muc-luc) · [Ôn bài 18](#giao-dich-kho) · [Chương 19 →](#sau-19)

---

<a id="sau-19"></a>

## Chương 19 · Thực hành tích hợp từ Spring bean tới cạnh vật lý và truy vấn

[← Bài 19 từng bước](#thuc-hanh) · [Mục lục chuyên sâu](#thu-vien)

Đây là buổi nên tự gõ lại khi bạn học xong phần lưu trữ. Tạo file **`graph-server/src/test/java/vn/graphplatform/lesson/HanhTrinhTest.java`** trên bản sao học tập. Dùng package con `lesson` và import [`AppTest`](../graph-server/src/test/java/vn/graphplatform/support/AppTest.java). Chạy bằng profile test do annotation chọn. Đoạn này tự tạo đồ thị tên ngẫu nhiên và xóa đúng đồ thị đó khi kết thúc.

```java
package vn.graphplatform.lesson;

import vn.graphplatform.support.AppTest;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.assertj.core.api.Assertions.*;
import vn.graphplatform.element.Graphs;
import vn.graphplatform.element.model.*;
import vn.graphplatform.element.storage.Codec;
import vn.graphplatform.graph.GraphService;
import vn.graphplatform.query.QueryService;
import vn.graphplatform.query.engine.*;
import vn.graphplatform.schema.SchemaService;
import vn.graphplatform.store.model.Table;

@AppTest
class HanhTrinhTest {
    @Autowired GraphService graphs;
    @Autowired SchemaService schemas;
    @Autowired Graphs data;
    @Autowired QueryService queries;

    @Test void tuDinhDenByteVaCauHoi() {
        var g = graphs.create("DEFAULT", "hoc" + UUID.randomUUID().toString().substring(0, 8), null, null);
        try {
            schemas.run(g, """
                schema.propertyKey('tuổi').asInt().create();
                schema.vertexLabel('người').useCustomizeStringId().properties('tuổi').create();
                schema.edgeLabel('quen').link('người', 'người').create();
                """);
            Edge canh = data.write(g, edit -> {
                for (String ten : List.of("An", "Bình", "Chi", "Dung", "Em"))
                    edit.addVertex("người", ten, Map.of("tuổi", 20));
                edit.addEdge("quen", "Bình", "Chi", Map.of());
                edit.addEdge("quen", "Chi", "An", Map.of());
                edit.addEdge("quen", "Dung", "An", Map.of());
                return edit.addEdge("quen", "An", "Bình", Map.of());
            });
            graphs.store(g).read(kho -> {
                byte[] di = kho.get(Table.OUT, Codec.outKey(canh.id()));
                assertThat(di).isNotNull();
                try (var den = kho.prefix(Table.IN, Codec.vertexKey("Bình"))) {
                    assertThat(den.next()).isTrue();
                    assertThat(den.value()).isEqualTo(di);
                    assertThat(den.next()).isFalse();
                }
                return null;
            });
            assertThatThrownBy(() -> data.write(g, edit -> {
                edit.addVertex("người", "Tam", Map.of("tuổi", 21));
                throw new IllegalStateException("dừng thử");
            })).isInstanceOf(IllegalStateException.class).hasMessage("dừng thử");
            long n = data.read(g, view -> view.vertices(Search.all()).count());
            assertThat(n).isEqualTo(5);
            for (var q : List.of(
                    new Query(Language.CYPHER, "MATCH (a)-[r]->(b) RETURN count(r)", null),
                    new Query(Language.GREMLIN, "g.E().count()", null))) {
                Object soCanh = queries.readRows(g, q).rows().getFirst().getFirst();
                assertThat(((Number) soCanh).longValue()).isEqualTo(4);
            }
        } finally {
            graphs.delete(g);
        }
    }
}
```

Ở thư mục `graph-server` đã chọn đúng JDK, chạy `mvn "-Dtest=HanhTrinhTest" test`. Đoạn mã đã chạy qua trong bản sao kiểm thử. Spring Boot tìm lớp cấu hình ứng dụng từ package cha. [`SystemIdentity`](../graph-server/src/test/java/vn/graphplatform/support/SystemIdentity.java) bao quanh phương thức test bằng danh tính hệ thống. Bài này đi qua bean và kho thật của profile test. Muốn đo phân quyền HTTP cần bài qua MockMvc với người dùng cụ thể.

### 19.1. Dừng ở năm vị trí

| Dòng nên dừng | Quan sát | Lý do |
|---|---|---|
| Sau `schemas.run` | Loại người, kiểu ID, tuổi và hai đầu của quen | Chuỗi nhiều dòng là ngôn ngữ khai báo schema, không phải mã Java được biên dịch lại. |
| Sau `data.write` đầu | `canh.id()`, nguồn, đích, loại | Lambda trả về cạnh cuối. Commit xong mới qua bước sau. |
| `den.next()` thứ nhất | Giá trị khóa IN của Bình và value của OUT | Bình chỉ có một cạnh vào. Hai khóa khác nhau nhưng cùng nội dung. Tránh gọi thêm next ở cửa sổ Evaluate vì sẽ làm dịch con trỏ. |
| Lệnh `throw` | Đỉnh Tam đã được yêu cầu ghi trong transaction | Bắt đúng ngoại lệ ở ngoài callback. Sau rollback, số đỉnh còn 5. |
| `longValue()` | Kiểu số và giá trị của từng engine | Tránh giả định hai bộ máy bọc số giống nhau. Mỗi câu trả một hàng, một cột, giá trị 4. |

**Thử phá một giả thuyết mỗi lần.** Thêm Dung → Bình. Hai lượt `den.next()` đầu cùng đúng, số cạnh thành 5. Hãy sửa test bằng cách đọc hết và xác minh cả hai chủ, tránh phụ thuộc thứ tự. Lần khác giữ đồ thị gốc và dời `throw` ra sau khi `data.write` trả về. Bây giờ đỉnh Tam đã được commit, phép đếm dự đoán là 6. Khôi phục bài gốc sau mỗi lần thử.

**Giới hạn của bằng chứng.** So value của hai phía trên cạnh không thuộc tính là điều kiện cần. Hai cạnh cùng nội dung cũng có thể thỏa. Bài nâng cao là giải mã khóa IN, khẳng định đúng ID nguồn và đích, thêm một thuộc tính cạnh, rồi kiểm tra cả hai bản sao thay đổi cùng nhau. Kiểm tra rollback chặt hơn bằng cách so tập ID trước và sau, vì cùng số lượng chưa khẳng định cùng người.

[↑ Mục lục](#muc-luc) · [Ôn bài 19](#thuc-hanh) · [Chương 20 →](#sau-20)

---

<a id="sau-20"></a>

## Chương 20 · Bên trong Cypher và Gremlin, từ cú pháp tới kế hoạch thực thi

[← Bài 20 từng bước](#truy-van) · [Mục lục chuyên sâu](#thu-vien)

### 20.1. Ngôn ngữ truy vấn và thư viện đồ thị

- [`run`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java#L59) nhận câu, ghi lịch sử, chuyển cho [`QueryRunner`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java) và [`QueryEngines`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryEngines.java). Hai bộ máy dùng chung interface [`QueryEngine`](../graph-server/src/main/java/vn/graphplatform/query/api/QueryEngine.java).
- [`GremlinEngine`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinEngine.java#L47) dùng Apache TinkerPop, parser Gremlin và [`GremlinGraph`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinGraph.java) để truy cập dữ liệu qua API đồ thị của dự án. [`GremlinTest`](../graph-server/src/test/java/vn/graphplatform/query/gremlin/GremlinTest.java) cho thấy cách dùng TinkerGraph làm mốc so sánh.
- [`CypherEngine`](../graph-server/src/main/java/vn/graphplatform/query/cypher/CypherEngine.java#L22) gọi [`Parser`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/CypherParser.java), tạo biểu diễn cú pháp qua [`Clause`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Clause.java) và [`Expr`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Expr.java), rồi [`Interpreter`](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/Interpreter.java) thực thi. Đây là cơ hội học cây cú pháp, scope biến, lập kế hoạch, lọc, sắp xếp và gộp nhóm. `equal` (bản cũ, `query/cypher/Cypher.java#L47`) còn minh họa logic ba giá trị có `null`.
- [`QueryLimits`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java) tách thời gian, số lần đọc và số kết quả. Cấu hình mặc định của truy vấn trực tiếp là 30 giây, 800.000 lượt đọc và 1.000 kết quả. Một truy vấn chỉ trả một con số vẫn có thể phải đọc hàng trăm nghìn cạnh. Xem [`QueryLimitTest`](../graph-server/src/test/java/vn/graphplatform/query/application/QueryLimitTest.java).
- [`ShortestPaths`](../graph-server/src/main/java/vn/graphplatform/execution/traversal/ShortestPaths.java) tìm đường ít cạnh bằng BFS hai đầu. [`WeightedPaths`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) tìm đường tổng trọng số nhỏ bằng Dijkstra. Với A → B giá 10, A → C giá 2, C → B giá 3, hai thuật toán trả lời hai câu hỏi khác nhau. Hãy giải thích vì sao kết quả lần lượt là 1 cạnh và tổng chi phí 5.

### 20.2. Mổ xẻ một câu Cypher đã có kết quả đối chứng

```cypher
MATCH (a)-[r]->(b) RETURN count(r)
```

1. **Cú pháp.** Đọc [`Parser`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/CypherParser.java) cùng [`Clause`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Clause.java) và [`Expr`](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Expr.java). Chuỗi đầu vào được biến thành cấu trúc mô tả mệnh đề MATCH, nút a, cạnh r hướng sang phải, nút b và phép chiếu có hàm count. Cấu trúc cây giữ quan hệ lồng nhau của phép toán. Dấu ngoặc sai và biến không tồn tại là hai loại lỗi khác nhau.
2. **Ngữ nghĩa.** `Checker` (bản cũ, `query/cypher/run/Checker.java`) và bước compile trong [`Interpreter`](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/Interpreter.java) theo dõi các tên đã gán, loại giá trị và cột kết quả. `verify` biên dịch để kiểm tra. Dữ liệu thật, giới hạn đọc hay xung đột lúc chạy vẫn có thể gây lỗi sau đó.
3. **Kế hoạch.** [`MatchPlan`](../graph-server/src/main/java/vn/graphplatform/query/cypher/plan/MatchPlan.java#L19) có `FindNode`, `FindEdge`, `Expand`, `Shortest` và `Filter`. Nếu biết ID của a, có thể tìm một đỉnh rồi mở rộng OUT. Nếu b mới là điểm xuất phát tốt, có thể đi ngược kế hoạch bằng IN mà vẫn giữ đúng hướng của mẫu. Phép lọc được đưa vào khi đã đủ biến. Muốn biết lựa chọn thật, xem danh sách `steps` trong debugger.
4. **Truy cập kho.** Quyết định bắt đầu từ đối tượng nào ở trên tách biệt với việc lựa chọn khoảng byte trong `Plan` (bản cũ, `element/storage/Plan.java`). Cùng một `FindNode` có thể đi qua LABEL hoặc INDEX tùy điều kiện và trạng thái schema.
5. **Dòng trung gian.** Bốn ánh xạ khớp là `(An, r1, Bình)`, `(Bình, r2, Chi)`, `(Chi, r3, An)` và `(Dung, r4, An)`, thứ tự ở đây chỉ để minh họa. Em không khớp. Đếm r cho 4, còn đếm số đích phân biệt chỉ có 3.
6. **Xuất.** [`run`](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/Interpreter.java) nhận tên cột và phát dòng. [`Rows`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) giữ giá trị gốc cho mã gọi, có giới hạn số giá trị. `Answer` (bản cũ, `query/Answer.java`) phục vụ cách trình bày kết quả. Đừng nhầm chúng với [`Rows`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) xử lý dòng trong interpreter hay [`Rows`](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) sinh khóa ghi.

**Khi nào cần giữ dữ liệu?** Lọc từng dòng có thể phát sớm. Đếm tổng phải chờ hết nhưng chỉ cần một bộ đếm cho một nhóm. `DISTINCT` cần nhớ khóa đã gặp. Sắp xếp tổng quát thường phải biết toàn bộ ứng viên. Với câu có ghi, interpreter hoàn tất từng mệnh đề trước khi đi tiếp để phép đọc phía trước không gặp dữ liệu do mệnh đề sau đang tạo. Vẽ thử lỗi nếu đang quét mọi đỉnh mà cứ gặp một đỉnh lại tạo thêm đỉnh trong chính tập đang quét.

### 20.3. Đọc Gremlin theo cách khác

```text
g.E().count()
g.V('Dung').out('quen').out('quen').out('quen').id()
```

Câu đầu là đối chứng đã chạy. Với câu hai, tự dự đoán các luồng phần tử Dung → An → Bình → Chi. Thêm một nhánh từ An sẽ làm tăng số đường trung gian. Hai đường tới cùng một đích có thể cho hai kết quả trước khi loại trùng. Khi dịch giữa hai ngôn ngữ, phải thống nhất hướng, độ dài, quy tắc lặp và cách đếm.

[`GremlinEngine`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinEngine.java#L47) dùng parser của TinkerPop. [`GremlinGraph`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinGraph.java) nối API của thư viện với dữ liệu dự án. [`SearchStrategy`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/SearchStrategy.java) kiểm tra bước, gộp `has` với bước tìm trước đó và có tối ưu cho đếm theo nhãn. Những bước như đọc ghi file hay tính toàn đồ thị qua `VertexComputing` bị chặn ở đây. Khi tra [tài liệu Apache TinkerPop](https://tinkerpop.apache.org/docs/current/reference/), đối chiếu phiên bản trong POM và tập bước được ứng dụng cho phép.

### 20.4. Chạy lại, chỉ đọc và giới hạn

[`run`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java#L59) thử thực thi trên view chỉ đọc. Khi cần editor, tín hiệu `WriteNeeded` dẫn tới đánh dấu đang ghi và thực thi lại trên view có quyền ghi theo luồng cho phép. `readOnly` chuyển tín hiệu này thành lỗi. Có thể nhìn thấy cùng một breakpoint hai lần. Đừng gắn tác dụng phụ ngoài kho vào đoạn có khả năng được chạy lại.

[`limited`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java) phối hợp Alarm, Budget, RunningQueries và LimitedView. Hãy đo riêng thời gian chờ hàng đợi, thời gian thực thi, lượt truy cập và số giá trị xuất. Trả về `count` duy nhất có thể đắt hơn trả năm ID. Một giới hạn kết quả nhỏ cũng không bảo đảm hàng đợi trống.

**Bài luyện.** Chạy `mvn "-Dtest=CypherTest,GremlinTest,QueryLimitTest" test`. Chọn một test ở [`CypherTest`](../graph-server/src/test/java/vn/graphplatform/query/cypher/CypherTest.java), viết lại bằng Gremlin nếu có cùng ngữ nghĩa. So đa tập kết quả, giữ số lần xuất hiện của mỗi giá trị. Chỉ so thứ tự khi câu hỏi có quy định thứ tự. Thử thêm điều kiện luôn sai, rồi so một giá trị vắng mặt với null và quan sát sự khác nhau giữa false và chưa biết.

[↑ Mục lục](#muc-luc) · [Ôn bài 20](#truy-van) · [Chương 21 →](#sau-21)

---

<a id="sau-21"></a>

## Chương 21 · Tác vụ nền, hủy việc, chạy lại và cách lưu kết quả OLAP

[← Bài 21 từng bước](#tac-vu) · [Mục lục chuyên sâu](#thu-vien)

### 21.1. Cùng một đồ thị, hai hợp đồng HTTP

Trong [`AlgorithmApiTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L39) biến `g` là `/api/v1.3/graphspaces/DEFAULT/graphs/{tên-đồ-thị}`. Hai ví dụ dưới dùng phần đường dẫn sau g. Chạy `mvn "-Dtest=AlgorithmApiTest#local+global" test` rồi dừng ở hai phương thức test.

```http
POST {g}/algorithms/oltp/shortestPath
Content-Type: application/json

{"source":"Dung","target":"Chi","direction":"OUT","max_depth":5}
```

Đọc [`local`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L169). Lấy ngay đường bốn đỉnh, ba cạnh. Thiếu target gây lỗi 400. Tên thuật toán lạ trả 404. Mục đích của OLTP ở nhóm API này là trả lời từ một vài điểm bắt đầu, dù số đỉnh thực sự phải xét vẫn có thể lớn.

```http
POST {g}/algorithms/olap/pagerank
Content-Type: application/json

{"compute.max_step":"50"}
```

Đọc [`global`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L189). Phản hồi ban đầu có `data.task_id`. GET `{g}/algorithms/olap/{id}` để kiểm tra trạng thái, sau đó GET `.../{id}/rows?page_no=1&page_size=2`. Trên đồ thị mẫu có năm hàng. Trang đầu có hai hàng, An đứng đầu. Tác vụ sssp tham chiếu đỉnh không tồn tại có thể được tiếp nhận rồi kết thúc FAILED. Máy khách cần phân biệt nhận việc với kết quả cuối, dừng hỏi khi tới trạng thái kết thúc và đặt hạn chờ.

### 21.2. Hàng đợi trong SQL

```text
             nhận được quyền chạy
NEW ──────────────────────────────→ RUNNING ──→ SUCCESS hoặc FAILED
 │                                    │
 └─────────────→ CANCELLED ←──────────┘
                  Khi khởi động lại, requeue chuyển RUNNING về NEW.
```

1. [`TaskService`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java) tạo bản ghi công việc. [`TaskRunner`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java) tham gia vòng đời Spring qua `SmartLifecycle`. Bộ chọn có thể được đánh thức khi giao dịch đã commit và kiểm tra định kỳ với khoảng chờ 5 giây. Nếu đưa việc đi trước commit, worker có thể tìm một dòng chưa tồn tại.
2. [`start`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java#L63) thực hiện `UPDATE ... WHERE id = ? AND status = 'NEW'`. Hai người cùng đọc NEW vẫn chỉ có một lần cập nhật thành công. Số dòng ảnh hưởng là tín hiệu ai được chạy.
3. Nhóm worker mặc định giới hạn bốn. Bộ chọn còn điều phối để không chạy chồng các tác vụ hệ thống của cùng đồ thị trong tiến trình này. `ConcurrentHashMap` theo dõi việc đang chạy trong bộ nhớ, SQL lưu trạng thái qua lần khởi động.
4. Cập nhật tiến độ được tiết chế theo mốc 500 ms. `finish` chỉ cập nhật RUNNING. Nếu cancel đã đổi trạng thái, kết thúc muộn không được ghi đè CANCELLED. Worker vẫn phải đi tới điểm kiểm tra hủy và tự nhả tài nguyên.
5. [`requeue`](../graph-server/src/main/java/vn/graphplatform/task/persistence/TaskRepository.java#L98) đưa việc RUNNING về NEW lúc khởi động. Trước khi triển khai nhiều bản ứng dụng dùng chung SQL, cần giải quyết quyền sở hữu worker còn sống. Một câu lệnh requeue toàn bảng không phân biệt tiến trình nào đang giữ việc.

**Tình huống khó.** Server có thể tắt sau commit RocksDB nhưng trước khi cập nhật lịch sử SQL. [`QueryTask`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryTask.java) thấy SUCCESS thì nhận ra đã xong, thấy WRITING thì báo tình trạng cần kiểm tra. Tự động chạy lại một lệnh tạo mới dễ làm dữ liệu tăng gấp đôi. `Watcher.writing` và `undone` kết nối pha ghi với lịch sử. Hãy phân biệt ba trạng thái của dòng task, dòng lịch sử và dữ liệu thật trong kho.

### 21.3. Tại sao kết quả thuật toán cũng có chỉ mục?

Trong `save` (bản cũ, `element/Results.java#L70`), `HEAD` ban đầu có `rows = -1`. Mỗi lô tối đa 2.000 hàng ghi vào bảng OLAP. `ROW` đi theo ID lần chạy và số thứ tự để phân trang. Khi mỗi đỉnh có một giá trị, `VALUE` đi theo ID lần chạy và ID đỉnh để tra nhanh điểm của đỉnh đó. Cuối cùng code cập nhật số hàng thật và giữ tối đa 20 đầu kết quả theo cơ chế dọn của lớp này.

Với năm đỉnh và PageRank, dự đoán một head, năm row, năm value cho lần chạy hoàn chỉnh. Tra `~pagerank` cần biết phạm vi dữ liệu người tính nhìn thấy. Cờ `whole` phân biệt kết quả trên toàn đồ thị với phần được phép xem. Số -1 biểu thị chưa hoàn chỉnh, số 0 là hoàn chỉnh và rỗng. `find` (bản cũ, `element/Results.java#L96`) lọc hai trường hợp này khác nhau.

**Bài thử.** Đặt breakpoint sau lô đầu, trước khi đổi head, quan sát từ một lượt đọc khác. Dùng [`TaskTest`](../graph-server/src/test/java/vn/graphplatform/task/application/TaskTest.java) để học cách kiểm tra tranh chấp. Tách ba điều kiện thành ba assertion độc lập gồm trạng thái SQL, worker đã thoát, tài nguyên đã đóng. Bài học này quay lại ở [chương 29](#sau-29).

[↑ Mục lục](#muc-luc) · [Ôn bài 21](#tac-vu) · [Chương 22 →](#sau-22)

---

<a id="sau-22"></a>

## Chương 22 · Nạp mạng vào RAM, mảng CSR, phân việc và dự trù bộ nhớ

[← Bài 22 từng bước](#da-luong) · [Mục lục chuyên sâu](#thu-vien)

### 22.1. Từ ID nghiệp vụ đến chỉ số nguyên

Đi từ [`Job.load`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L87) về [`readAll`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryService.java). Một snapshot cung cấp tập dữ liệu người chạy được thấy. Đường này dùng giới hạn khác truy vấn tương tác và vẫn gọi kiểm tra còn được chạy qua `alive`. Nhiều phép tính toàn mạng sẽ duyệt đi duyệt lại cùng cạnh. Nạp một lần giúp tránh trả giá giải mã khóa và đi qua JNI ở mỗi vòng lặp.

| Vật trong `Job.read` | Chiều ánh xạ | Vì sao cần |
|---|---|---|
| `Object[] ids` | Số thứ tự → ID | Ghi kết quả ra đúng An, Bình… |
| `Map<Object, Integer> numbers` | ID → số thứ tự | Đổi hai đầu cạnh sang số nguyên, loại đỉnh lặp |
| `int[] from, to` | Cạnh thứ i → nguồn và đích | Dựng kề cho cả hai chiều |
| `double[] weights` | Cạnh thứ i → số | Chỉ cấp khi cần. Thiếu giá trị ở bước nạp này có thể là NaN. |
| `BitSet` | Vị trí đỉnh → đúng hoặc sai | Đánh dấu đỉnh thỏa điều kiện mà không nhân bản đỉnh |

Sau lọc, cạnh thiếu một trong hai đầu bị bỏ. Thử bỏ Chi. Từ bốn cạnh gốc sẽ chỉ còn An → Bình và Dung → An. Em vẫn là một đỉnh. Hai khái niệm lọc và đánh dấu khác nhau ở việc đỉnh còn tham gia mạng hay không.

### 22.2. Tự dựng Compressed Sparse Row

Quy ước riêng cho phép tính tay là An 0, Bình 1, Chi 2, Dung 3, Em 4. Các cạnh được đưa vào đúng thứ tự chương 1. Ở lần chạy thật hãy xem mảng ids, vì thứ tự đọc có thể khác. Hai hàng của IN số 0 là Chi và Dung, tức 2 và 3.

```text
from       [0, 1, 2, 3]       to         [1, 2, 0, 0]
OUT.start  [0, 1, 2, 3, 4, 4] OUT.to     [1, 2, 0, 0]
IN.start   [0, 2, 3, 4, 4, 4] IN.to      [2, 3, 0, 1]
```

1. Tạo `start` dài V + 1 chứa số 0. Với mỗi nguồn u, tăng `start[u + 1]`. Lệch một ô để dành ô đầu bằng 0.
2. Cộng dồn từ trái sang phải. Đoạn của u là `[start[u], start[u + 1])`. Hai mốc bằng nhau biểu diễn đỉnh không có hàng xóm theo chiều đó. Phần tử cuối bằng E.
3. Sao chép các mốc bắt đầu sang `next`. Từng cạnh u → v ghi v vào `to[next[u]++]`. Dùng bản sao để giữ nguyên mốc cho mọi lần đọc sau. Nếu mang trọng số, ghi vào cùng vị trí.
4. Đổi vai trò nguồn đích để dựng IN. Tính điểm của An từ những người trỏ tới An chỉ cần xét đoạn IN từ 0 tới trước 2.

So một ma trận kề dày đặc với mảng CSR. Ma trận cần V² ô ngay cả khi hầu hết bằng 0. Một chiều CSR với chỉ số int cần gần `4 × (V + 1 + E)` byte phần tử thô khi không có trọng số. Với đồ thị mẫu là 40 byte mỗi chiều, chưa có header, mảng ID, map và đối tượng bao ngoài. Đổi lại, kiểm tra một cạnh cụ thể có thể phải tìm trong cả đoạn kề. Mảng được xây một lần rất hợp cho đọc lặp, chèn giữa một đoạn sẽ tốn hơn.

**Ví dụ thứ hai dưới đây dùng mạng ba đỉnh riêng** để làm lộ hai trường hợp chưa có ở chương 1 là cạnh song song và cạnh tự nối.

### 22.3. Vì sao tách Network khỏi Job?

[`Network`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java) giữ dữ liệu của một lần nạp. [`Job`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) điều phối nạp, giới hạn bộ nhớ, chia việc, báo tiến độ và dừng. [`PageRank`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java) cài thuật toán trên hai lớp đó. [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java) là bean dùng chung, tạo `new Job(...)` riêng cho mỗi lượt trong `try-with-resources`. Đặt `rank` hoặc `stopped` làm trạng thái chung của bean sẽ khiến những lần chạy khác nhau ảnh hưởng lẫn nhau.

**Ví dụ chạy tay.** Ba đỉnh A, B, C được đánh số 0, 1, 2. Có bốn cạnh A → B hai lần, B → C một lần và C → C một lần.

```java
var out = Links.of(3, 4,
    new int[]{0, 0, 1, 2},
    new int[]{1, 1, 2, 2}, null);
```

| Giá trị đã kiểm tra bằng Java | Kết quả | Cách đọc |
|---|---|---|
| `out.start()` | `[0, 2, 3, 4]` | Vị trí bắt đầu của từng đỉnh và mốc kết thúc cuối cùng. |
| `out.to()` | `[1, 1, 2, 2]` | Hai hàng xóm đầu của A đều là B. |
| `out.degree(0)` | `2` | `start[1] - start[0]`. |
| `out.distinct().start()` | `[0, 1, 2, 2]` | Đã bỏ cạnh lặp và cạnh tự nối. |
| `out.distinct().to()` | `[1, 2]` | Theo chiều đi còn A → B và B → C. |

[`Links.of`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java#L15) dùng cách lưu **Compressed Sparse Row (CSR)**. Đếm bậc, cộng dồn để xác định đoạn, sau đó điền mảng. Với V đỉnh và E cạnh, dựng một chiều mất O(V + E), lấy bậc mất O(1), duyệt hàng xóm mất O(bậc của đỉnh). [`distinct`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AdjacencyArray.java#L63) còn sắp xếp từng đoạn nên có chi phí riêng.

**Câu phân biệt quan trọng.** `out.distinct()` chỉ xử lý chiều đi. [`both()`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java#L66) ghép cả hai chiều và giữ trùng. `simple()` dùng `both().distinct()` nên B có hai hàng xóm A, C. Kết quả được tính lúc cần và giữ lại. Trước khi gọi song song, kiểm tra ai khởi tạo các trường cache này và ai có thể ghi vào mảng.

### 22.4. Chia việc trên CPU

[`Job`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) giới hạn số luồng theo số CPU JVM nhìn thấy. Trước khi song song hóa, viết một dòng cho từng mảng, ai đọc, ai ghi và có thể đụng cùng ô không. Với PageRank, một luồng chịu trách nhiệm một đích thì có thể cộng dồn cục bộ. Nếu thay thành mỗi luồng đẩy điểm từ nguồn đi, hai nguồn có thể cùng cộng vào An và làm mất một lần cập nhật.

Kích thước khối 1.024 khiến năm đỉnh không đủ để đánh giá khả năng tăng tốc. Chọn ba cỡ gần ranh giới 1.023, 1.024, 1.025 rồi thử mạng lớn hơn nhiều. So kết quả trước khi so thời gian. Ghi riêng lúc nạp, tính và ghi đầu ra. Một đỉnh có bậc rất lớn có thể khiến hai khối cùng số đỉnh cần thời gian rất khác nhau.

### 22.5. Ước lượng bộ nhớ thay vì đoán

[`Job.load`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L87) dùng công thức dự trù dưới đây. Với 100.000 đỉnh, 300.000 cạnh, 4 luồng tính, phép tính là

```text
V × (400 + 40 × threads) + E × 48
= 100.000 × 560 + 300.000 × 48
= 70.400.000 byte ≈ 67,14 MiB
```

Đây là số để xin quota trước khi nạp. Heap thực còn phụ thuộc dạng ID, đối tượng, mảng tạm và từng thuật toán. [`Memory`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmMemory.java) mặc định dành một nửa `Runtime.maxMemory()` cho quota. [`StoreProperties`](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java) lại chọn bộ đệm RocksDB dựa vào bộ nhớ hệ thống. Cần theo dõi cả heap và bộ nhớ ngoài heap của thư viện native.

**Bài tập quan trọng.** `Job.load` đếm số đỉnh và cạnh nhìn thấy trước khi áp `filter.vertex_expr` và `filter.edge_expr` trong `read`. Mảng đầu vào cũng được cấp theo số đếm ban đầu. Thử lọc còn 1% dữ liệu, so sánh số byte xin trước với kích thước mạng cuối cùng. Đây là lý do thông báo “lọc bớt” có thể chưa giải quyết được lỗi thiếu quota. Đọc [`memory`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L1418).

**Bài kiểm tra.** Nếu tăng từ 4 lên 8 luồng thật, chỉ phần dự trù theo luồng tăng `100.000 × 40 × 4 = 16.000.000` byte. Tăng số luồng có thể làm việc bị từ chối sớm hơn. Theo dõi cả việc trả quota khi gặp ngoại lệ, khi hủy và khi hết dữ liệu.

[↑ Mục lục](#muc-luc) · [Ôn bài 22](#da-luong) · [Chương 23 →](#sau-23)

---

<a id="sau-23"></a>

## Chương 23 · BFS, BFS hai đầu, Dijkstra và cách dựng lại đường đi

[← Bài 23 từng bước](#duong-di) · [Mục lục chuyên sâu](#thu-vien)

### 23.1. Viết thuật toán Java trước khi đọc framework

Tạo `TimDuong.java` cạnh `BuoiDau.java` của [chương 3](#sau-03). Mục tiêu là tìm một đường ít cạnh nhất trên đồ thị có hướng không trọng số. Đầu vào là bảng kề đã có dòng cho cả đỉnh cô lập. Quy ước bài tập dùng danh sách rỗng nếu không có đường hoặc thiếu đỉnh.

```java
import java.util.*;

public class TimDuong {
    static List<String> tim(Map<String, List<String>> di, String dau, String cuoi) {
        if (!di.containsKey(dau) || !di.containsKey(cuoi)) return List.of();
        var doi = new ArrayDeque<String>();
        var truoc = new HashMap<String, String>();
        doi.addLast(dau);
        truoc.put(dau, dau);
        while (!doi.isEmpty()) {
            String u = doi.removeFirst();
            if (u.equals(cuoi)) break;
            for (String v : di.getOrDefault(u, List.of())) {
                if (truoc.putIfAbsent(v, u) == null) doi.addLast(v);
            }
        }
        if (!truoc.containsKey(cuoi)) return List.of();
        var ketQua = new ArrayList<String>();
        for (String v = cuoi; ; v = truoc.get(v)) {
            ketQua.add(v);
            if (v.equals(dau)) break;
        }
        Collections.reverse(ketQua);
        return ketQua;
    }

    public static void main(String[] args) {
        var di = BuoiDau.lapBang(List.of(
            new BuoiDau.Canh("An", "Bình"), new BuoiDau.Canh("Bình", "Chi"),
            new BuoiDau.Canh("Chi", "An"), new BuoiDau.Canh("Dung", "An")));
        di.put("Em", List.of());
        System.out.println(tim(di, "Dung", "Chi"));
        System.out.println(tim(di, "Chi", "Dung"));
        System.out.println(tim(di, "Em", "Em"));
    }
}
```

```powershell
javac -encoding UTF-8 BuoiDau.java TimDuong.java
java TimDuong
```

```text
[Dung, An, Bình, Chi]
[]
[Em]
```

### 23.2. Chạy từng bước và chứng minh kết quả

| Lấy khỏi đầu hàng đợi | Điều mới biết | Đuôi hàng đợi sau xử lý |
|---|---|---|
| Bắt đầu | `truoc[Dung] = Dung` làm mốc | Dung |
| Dung | `truoc[An] = Dung` | An |
| An | `truoc[Bình] = An` | Bình |
| Bình | `truoc[Chi] = Bình` | Chi |
| Chi | Chạm đích, dừng, lần ngược Chi → Bình → An → Dung | Rỗng |

**Bất biến BFS.** Hàng đợi FIFO lấy đỉnh theo khoảng cách không giảm. Khi xử lý tầng k, mọi đỉnh mới tìm được có một đường dài k + 1. Nếu có đường ngắn hơn, đỉnh áp chót trên đường ngắn đó đã được lấy ra ở tầng trước và đỉnh này phải được đánh dấu sớm hơn. Do vậy có thể ghi cha khi đưa vào hàng đợi lần đầu. `putIfAbsent` vừa thử đã gặp chưa vừa đặt cha. Trên đường Chi → Dung, gặp lại Chi sau một vòng không đưa Chi vào hàng đợi nữa.

Mỗi đỉnh vào hàng đợi tối đa một lần. Mỗi cạnh đi ra từ đỉnh đã thăm được xét tối đa một lần. Với thao tác hash trung bình O(1), thời gian O(V + E), bộ nhớ bổ sung O(V), còn bảng kề đầu vào chiếm O(V + E). Dùng `removeFirst` và `addFirst` cùng nhau biến thao tác thành LIFO. Thử đồ thị có một nhánh dài và một nhánh ngắn để thấy DFS có thể gặp đích theo nhánh dài trước.

### 23.3. Vì sao dự án cần hai phía?

[`find`](../graph-server/src/main/java/vn/graphplatform/execution/traversal/ShortestPaths.java) nhận hàm cung cấp cạnh `Steps`. Một phía từ nguồn đi đúng hướng, phía từ đích lần ngược. Ở mỗi lượt mở rộng một tầng của phía có biên nhỏ hơn. Khi hai phía gặp, code ghép thông tin cha thành đường. Với đồ thị mẫu, mỗi tầng đầu chỉ có một đỉnh, điều kiện `<=` có thể khiến phía nguồn được chọn liên tục. Thuật toán hai đầu không nhất thiết luân phiên từng bên.

Nếu hệ số phân nhánh đều b và đích cách d, hình dung hai cây sâu khoảng d/2 thay một cây sâu d. Đây là trực giác trong trường hợp thuận lợi. Đồ thị lệch bậc, có chu trình và hướng có thể làm lợi ích nhỏ. Xét thêm chi phí đọc kho, kiểm tra quyền và dựng kết quả.

`all = true` cần giữ nhiều đường đến cùng một đỉnh ở cùng độ sâu. Với hình thoi S → X → T và S → Y → T, cả X và Y là cha hợp lệ của T. Một map con → một cha sẽ mất một đường. Nối k hình thoi liên tiếp có thể tạo 2^k đường ngắn nhất. Không thể hứa thời gian O(V + E) cho thao tác **xuất mọi đường**. `Predicate<List<Edge>>` cho nơi nhận báo dừng.

### 23.4. Dijkstra và thời điểm được chốt đích

Dùng ví dụ có trọng số riêng là A → B giá 10, A → C giá 2, C → B giá 3. BFS trả A → B vì ít cạnh nhất. Dijkstra cần tối thiểu hóa tổng, nên phải trì hoãn chốt B.

| Lần lấy khỏi PriorityQueue | Cập nhật | Hàng đợi theo độ ưu tiên |
|---|---|---|
| A giá 0 | best[B] = 10, best[C] = 2 | C2, B10 |
| C giá 2 | 2 + 3 < 10, thay best[B] bằng 5 | B5, B10 |
| B giá 5 | Chốt B qua cạnh từ C. Có thể dừng cho một đích. | B10 cũ |
| Nếu tiếp tục | B đã nằm trong done, bỏ qua bản cũ | Rỗng |

[`spread`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) dùng `PriorityQueue<Arrival>` xếp theo khoảng cách rồi thứ tự đưa vào. `best` giữ giá tốt nhất đã biết, `done` giữ đỉnh đã chốt, `via` nhớ cạnh đi tới để phục hồi đường. Đưa thêm bản mới rẻ hơn việc tìm bản cũ bên trong heap. Hệ quả là heap có thể giữ O(E) phần tử và chi phí trong mô hình kề ở RAM tới O((V + E) log(E + 1)) với kiểu cài đặt này.

Điều kiện trọng số không âm đảm bảo một đường qua điểm chưa chốt không thể làm chi phí giảm đột ngột sau khi đã chọn giá nhỏ nhất. Ví dụ A → B giá 2, A → C giá 4, C → B giá −5 sẽ làm kết luận chốt B sớm sai. [`weight`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java#L130) kiểm tra số âm khi duyệt cạnh và mặc định 1 khi vắng trọng số. Không nên diễn giải thành đã quét trước toàn bộ đồ thị để xác nhận mọi cạnh hợp lệ.

**Bài đối chiếu.** Đọc [`LocalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java#L48) và [`LocalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java#L48). Thử hai đường cùng giá, trọng số 0, thiếu trọng số, ngưỡng sâu 2 và một đỉnh không tới được. Khi có nhiều nghiệm tối ưu, kiểm tra hai đầu, tính hợp lệ của mỗi cạnh và tổng chi phí trước khi khẳng định một chuỗi cụ thể.

[↑ Mục lục](#muc-luc) · [Ôn bài 23](#duong-di) · [Chương 24 →](#sau-24)

---

<a id="sau-24"></a>

## Chương 24 · Tính tay PageRank, PPR và năm phép đo độ trung tâm

[← Bài 24 từng bước](#pagerank) · [Mục lục chuyên sâu](#thu-vien)

### 24.1. Ai quan trọng theo nghĩa nào?

Nếu hỏi ai được nhiều người trỏ tới, An thắng bằng hai cạnh vào. Nếu hỏi ai có thể đi đến nhiều người khác, Dung có thể tới ba người, còn An chỉ tới hai người khác. Nếu hỏi người đi ngẫu nhiên hay dừng ở đâu, phải xét cả mạng và cách xử lý đỉnh Em. Mỗi cách hỏi cần một hàm mục tiêu riêng.

### 24.2. Đọc công thức từ đúng các mảng trong PageRank

Gọi `x[v]` là điểm hiện tại, `h[v]` là phân phối khi bắt đầu lại, `d` là damping, `deg[u]` là bậc ra. Một đỉnh u chia đều điểm của nó cho từng cạnh đi ra. Đỉnh không có đường ra đóng góp vào tổng S. Dùng S để trả lại phần điểm này theo h.

```text
share[u] = x[u] / deg[u] nếu deg[u] > 0, ngược lại bằng 0
S        = tổng x[u] tại các đỉnh có deg[u] = 0
next[v]  = d × tổng share[u] qua mọi cạnh u → v
         + (1 − d + d × S) × h[v]
change   = tổng |next[v] − x[v]| trên toàn bộ đỉnh
```

**Vì sao tổng vẫn bằng 1?** Nếu x có tổng 1 thì các cạnh chuyển được tổng 1 − S. Tổng mới là `d(1 − S) + (1 − d + dS) × 1 = 1`. Đây là phép thử rất mạnh cho lỗi quên đỉnh cô lập hoặc chia nhầm bậc vào. Khi dùng double, so sai số trong ngưỡng thích hợp.

Lấy d = 0,85 và h đều 0,2. Vòng đầu S là 0,2 của Em. Phần cơ sở mỗi người nhận là `(0,15 + 0,85 × 0,2) × 0,2 = 0,064`. An nhận thêm `0,85 × (0,2 + 0,2)` từ Chi và Dung. Vòng hai phần cơ sở giảm còn 0,04088 vì S bây giờ là 0,064. Bình nhận nhiều điểm do An đứng cao ở vòng trước.

| Vòng | An | Bình | Chi | Dung | Em | Tổng độ thay đổi |
|---:|---:|---:|---:|---:|---:|---:|
| 0 | 0,2 | 0,2 | 0,2 | 0,2 | 0,2 | Chưa tính |
| 1 | 0,404 | 0,234 | 0,234 | 0,064 | 0,064 | 0,544 |
| 2 | 0,29418 | 0,38428 | 0,23978 | 0,04088 | 0,04088 | 0,31212 |
| 3 | 0,275511 | 0,287003 | 0,363588 | 0,036950 | 0,036950 | 0,247615 |
| 10 | 0,341777 | 0,294266 | 0,291669 | 0,036145 | 0,036145 | 0,076209 |
| 50 | 0,320572 | 0,308672 | 0,298467 | 0,036145 | 0,036145 | 0,00011449 |
| 66 | 0,320581 | 0,308639 | 0,298491 | 0,036145 | 0,036145 | 0,00000850 |

Các số trên được tính độc lập theo công thức, làm tròn khi trình bày. Với ngưỡng mặc định 0,00001, sau 50 bước vẫn chưa đạt. Bài API chương 21 kiểm tra trường `converged` có mặt. Trạng thái chạy thành công và hội tụ là hai thông tin riêng. [`maxStep`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L75) mặc định 10. Muốn quan sát bước 66 hãy tăng trần, chẳng hạn 100. Mỗi vòng đọc V đỉnh và E cạnh, chi phí O(V + E), thêm O(V) ô cho các vector. Tổng thời gian tăng theo số vòng thực chạy.

### 24.3. Đọc PageRank thành một bài học về xử lý song song

1. [`global`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java#L26) lấy mạng và chia đều xác suất đầu. `personal` đặt toàn bộ xác suất ban đầu vào một đỉnh.
2. [`spread`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java#L88) tính phần mỗi đỉnh chia cho cạnh đi ra. Khi đỉnh không có cạnh đi ra, phần xác suất đó được gom vào `stuck` để phân phối lại.
3. Luồng tính đỉnh `v` duyệt cạnh đi vào và ghi đúng ô `then[v]`. Vòng hiện tại đọc từ `now`, vòng tiếp theo nhận `then`. Cách dùng hai mảng tránh đọc kết quả đang cập nhật dở trong cùng vòng.
4. [`sum`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java#L171) chia thành khối 1.024 phần tử và cộng các tổng con theo thứ tự xác định. Phép cộng số thực có sai số phụ thuộc thứ tự. Đây là lý do cần kiểm tra kết quả khi đổi số luồng.
5. Thuật toán dừng khi mức thay đổi đủ nhỏ hoặc chạm trần số vòng. [`pageRank`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L302) đối chiếu với nghiệm hệ phương trình. [`sameForAnyThreads`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L1365) thử tham số song song 1, 2, 7, 7. Số luồng thực còn bị giới hạn theo CPU.

**PPR.** Thay h bằng 1 ở Dung và 0 ở mọi đỉnh khác, cũng khởi tạo x bằng h. Sau bước đầu Dung giữ 0,15, An có 0,85. Nếu chọn Em làm nguồn thì S = 1 và điểm trở về Em toàn bộ. Thử đối chiếu nhánh personal của [`PageRank`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java). Hai truy vấn dùng cùng hệ số damping có thể xếp hạng khác nhau vì phân phối khởi đầu khác.

### 24.4. Năm phép đo khác trong Centrality

| Phép đo | Tính như thế nào? | Câu hỏi để tự kiểm tra |
|---|---|---|
| [Degree](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | Đếm cạnh IN, OUT hoặc cả hai. | Một cạnh song song có làm tăng bậc? Có. Muốn đếm người phân biệt, xem simple. |
| [Closeness](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | Đo khoảng cách từ nguồn **tới** đỉnh. Hiệu chỉnh theo tỉ lệ nguồn tới được. | Tới An từ Chi, Dung, Bình mất 1, 1, 2. Điểm khi lấy đủ nguồn là (3/4) × (3/4) = 0,5625. |
| [Betweenness](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | Cộng phần đường ngắn nhất đi qua đỉnh, sau đó chuẩn hóa. | Hai đường ngắn bằng nhau qua X và Y cho mỗi bên 1/2 đóng góp của cặp, trước chuẩn hóa. |
| [Stress](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | Đếm số đường ngắn nhất đi qua, có điều chỉnh khi lấy mẫu. | Trong cùng hình thoi, mỗi bên có một đường. |
| [Eigenvector](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | Nhận điểm hàng xóm, giữ thêm điểm cũ và chuẩn hóa độ dài vector về 1. | Kiểm tra tổng bình phương, phân biệt với tổng xác suất của PageRank. |

**Đọc Brandes.** Với nguồn S trên hình thoi của chương 23, đếm số đường ngắn đến S, X, Y, T lần lượt là 1, 1, 1, 2. BFS cho thứ tự theo khoảng cách. Duyệt ngược thứ tự ấy, T truyền phần phụ thuộc cho X và Y theo tỉ lệ số đường, mỗi bên 1/2. Cách gộp này tránh phải dựng từng chuỗi đường. Khi đọc [`Centrality`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java#L21), theo dõi mảng khoảng cách, số đường và phụ thuộc ở từng nguồn. Với s nguồn trên mạng không trọng số, trực giác chi phí của việc duyệt từ mỗi nguồn là O(s × (V + E)), chưa tính chuẩn bị mạng và gộp kết quả. Hạ `sample_rate` đổi lượng công việc lấy độ chính xác. Đo sai lệch với kết quả đủ nguồn trên mạng nhỏ trước khi dùng.

**Bài thực hành.** Đổi duy nhất cạnh Dung → An thành Dung → Bình, tính lại hai vòng. Đổi tên theo chu kỳ An → Bình → Chi → An cho ba đỉnh trong tam giác sẽ cho cách kiểm tra nhanh vị trí điểm mới. Đọc các test [trung tâm](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java) và [vector riêng](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java).

[↑ Mục lục](#muc-luc) · [Ôn bài 24](#pagerank) · [Chương 25 →](#sau-25)

---

<a id="sau-25"></a>

## Chương 25 · Thành phần liên thông, tam giác, độ tương tự và cộng đồng

[← Bài 25 từng bước](#cong-dong) · [Mục lục chuyên sâu](#thu-vien)

### 25.1. WCC bằng Union-Find

WCC bỏ qua hướng. Đọc [`weak`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java#L22) với cách đánh số 0 đến 4 của chương 22. Khởi tạo mỗi đỉnh là cha của nó. Với mỗi cạnh, tìm hai gốc rồi nối gốc có số lớn vào gốc có số nhỏ. Duyệt danh sách OUT một lần đã xét đủ các cạnh cần hợp nhất.

```text
ban đầu      [0, 1, 2, 3, 4]
An → Bình    [0, 0, 2, 3, 4]
Bình → Chi   [0, 0, 0, 3, 4]
Chi → An     [0, 0, 0, 3, 4]
Dung → An    [0, 0, 0, 0, 4]
```

Kết quả là {An, Bình, Chi, Dung} và {Em}. `root` cho một đỉnh trỏ lên ông của nó rồi bước tiếp, rút ngắn đường tìm gốc dần. Code hợp nhất theo số đại diện. Khi học chứng minh độ phức tạp Union-Find có union by rank, cần so điều kiện của chứng minh với quy tắc hợp nhất thật ở đây. Viết test so phân hoạch, vì thay thứ tự đánh số có thể đổi tên nhóm đại diện.

### 25.2. SCC bằng Tarjan với ngăn xếp tự quản

SCC giữ hướng và yêu cầu đi được cả hai chiều theo đường có hướng. Dung tới An nhưng An không về được Dung. Do đó có ba thành phần {An, Bình, Chi}, {Dung}, {Em}.

| Mảng trong [`strong`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java#L31) | Vai trò |
|---|---|
| `order[v]` | Lần đầu DFS thăm v, giá trị âm nếu chưa thăm |
| `low[v]` | Mốc sớm nhất liên quan đến nhánh DFS còn mở, cập nhật từ con và cạnh tới đỉnh chưa đóng nhóm |
| `open` | Các đỉnh đã thăm chưa chốt thành phần |
| `path` và `next` | Thay ngăn xếp lời gọi đệ quy và lưu cạnh kế tiếp cần xét khi quay về |
| `group` | Mã nhóm đã chốt. Giá trị âm là chưa chốt. |

Đi từ An, lần lượt gán order 0, 1, 2 cho An, Bình, Chi. Cạnh Chi → An làm low của Chi xuống 0. Khi quay về, low của Bình cũng xuống 0. Tại An, low bằng order, lấy Chi, Bình, An khỏi open đến đúng An. Sau đó DFS bắt đầu ở Dung. Đích An đã có group, nên cạnh này không kéo low của Dung về 0. Em tự đóng một nhóm. Chi tiết quyết định là phân biệt **đã thăm** và **vẫn mở**.

Mỗi đỉnh được mở và đóng một lần. `next` chỉ tiến, mỗi cạnh được xét một lần. Chi phí O(V + E), mảng phụ O(V). Trên đường rất dài, bộ nhớ cho ngăn xếp tường minh nằm ở heap thay vì tăng chiều sâu gọi phương thức Java. Thêm cạnh Chi → Dung sẽ khiến bốn người có thể đến nhau và còn hai SCC.

### 25.3. Đếm tam giác đúng một lần

[`Triangles`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java#L18) bắt đầu bằng `network.simple()`. Bậc An, Bình, Chi, Dung, Em lần lượt là 3, 2, 2, 1, 0. Đặt thứ tự theo bậc tăng dần, hòa thì theo số đỉnh, định hướng mỗi cạnh từ nhỏ sang lớn **trong thứ tự này**. Đây là hướng phục vụ đếm. Quan hệ gốc trong kho vẫn giữ nguyên.

- Bình có đích An và Chi theo thứ tự vừa tạo. Chi có đích An. Giao hai danh sách khi xét Bình → Chi được An.
- Với ba đỉnh x < y < z, chỉ cạnh x → y có z trong cả hai danh sách đi tiếp. Hai cạnh kia không thể nhận lại đỉnh nhỏ hơn. Mỗi tam giác vì thế được phát hiện một lần.
- Danh sách đã sắp theo chỉ số. Hai con trỏ so phần tử hiện tại, tiến con trỏ nhỏ hơn, hoặc tiến cả hai khi bằng nhau. Mỗi phép giao tốn tối đa tổng độ dài hai đoạn. Mỗi lần gặp tăng ba ô trong `AtomicLongArray`, nên tổng số tam giác bằng tổng bộ đếm chia 3.

| Đỉnh | Hàng xóm phân biệt, bỏ hướng | Tam giác qua đỉnh | Clustering cục bộ |
|---|---|---:|---:|
| An | Bình, Chi, Dung | 1 | 1/3 |
| Bình | An, Chi | 1 | 1 |
| Chi | An, Bình | 1 | 1 |
| Dung | An | 0 | 0 |
| Em | ∅ | 0 | 0 |

Với d ≥ 2, số cặp hàng xóm là d(d−1)/2, hệ số bằng số tam giác chia số cặp đó. [`clustering`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java#L41) đặt 0 cho d < 2. Trung bình trên cả năm bằng 7/15. Nếu đảo chiều một cạnh tam giác, tam giác vô hướng vẫn còn trong khi chu trình có hướng có thể biến mất.

### 25.4. K-core và Jaccard

[K-core](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java) loại các đỉnh bậc nhỏ hơn k. Mỗi lần bỏ một đỉnh, giảm bậc của hàng xóm và đưa vào hàng chờ ngay khi rơi qua ngưỡng. Với `kcore.degree_k = 2`, loại Dung và Em, An giảm từ 3 xuống 2, tam giác còn nguyên. Với k mặc định 3, sau đợt đầu An cũng bị loại. Chỉ lọc bậc đúng một lượt sẽ kết luận sai. Vòng bóc lớp chạy O(V + E) sau khi có mạng đơn.

[Jaccard](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java) của An với Bình là `|N(An) ∩ N(Bình)| / |N(An) ∪ N(Bình)| = 1/4`. Chi là hàng xóm chung. Code đi hai bước từ nguồn và tăng số lần tới từng đích để tính giao. Mẫu số bằng tổng hai bậc trừ phần chung. Nhánh trả số cho đỉnh nguồn hoặc không có giao dùng `Double.NaN` làm dấu, cần kiểm tra thêm lớp xuất kết quả khi muốn phân biệt bị bỏ qua với điểm 0. [`CommonNeighbors`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/CommonNeighbors.java) còn cho Adamic-Adar cộng `1/ln(d)` và Resource Allocation cộng `1/d` theo bậc trung gian hợp lệ. Một người quen chung rất phổ biến sẽ có trọng số thấp hơn người ít kết nối.

### 25.5. Từ liên thông đến phát hiện cộng đồng

Xét ví dụ mới gồm hai tam giác rời nối nhau đúng một cầu, bảy cạnh đều trọng số 1. WCC có một nhóm. Trực giác cộng đồng cho hai nhóm vì bên trong có sáu cạnh, chỉ một cạnh đi qua ranh giới. Đây là ba cách đặt tiêu chuẩn khác nhau.

1. LPA (bản cũ, `algorithm/olap/Labels.java#L30`) khởi tạo mỗi đỉnh một nhãn, duyệt thứ tự đã xáo, bỏ phiếu bằng nhãn của hàng xóm. Đỉnh đổi khi nhãn ứng viên có nhiều phiếu hơn nhãn đang giữ. Quan sát cách xử lý hòa và việc đọc nhãn vừa cập nhật.
2. SLPA (bản cũ, `algorithm/olap/Labels.java#L66`) nhớ nhiều nhãn theo vòng. Hàng xóm nói một nhãn đã nhớ, đỉnh nhận nhãn nhiều phiếu. Cuối cùng giữ tối đa `slpa.k` nhãn phổ biến. Đổi từ một nhãn sang lịch sử nhãn làm bộ nhớ tăng theo V × số vòng.
3. [Louvain](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Louvain.java#L26) thử chuyển đỉnh để tăng modularity, gộp mỗi nhóm thành một đỉnh mang trọng số bên trong, rồi tiếp tục trên mạng nhỏ hơn. Tại resolution = 1, hai nhóm tam giác trên có tổng bậc mỗi nhóm 7, tổng bậc toàn mạng 14. Điểm của phân hoạch đó là `2 × (6/14 − (7/14)²) = 5/14`, cao hơn điểm 0 khi gộp tất cả. Đây là phép chấm cho hai phân hoạch cụ thể. Cách tìm bằng cải thiện cục bộ không bảo đảm tìm cực đại toàn cục.

**Bài tự kiểm.** Thay một cạnh bằng hai cạnh song song, giữ nguyên kết nối. Dự đoán WCC, SCC và số tam giác không đổi, bậc đếm cạnh có thể tăng. Với LPA đọc việc dùng `both()`, với Louvain kiểm tra tổng trọng số. Đối chiếu [`GlobalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L52), [`GlobalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L52), [`GlobalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L52) và [`GlobalAlgorithmsTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java#L52).

[↑ Mục lục](#muc-luc) · [Ôn bài 25](#cong-dong) · [Chương 26 →](#sau-26)

---

<a id="sau-26"></a>

## Chương 26 · Tra cứu toàn bộ 53 mục đăng ký thuật toán theo mã nguồn

[← Bài 26 từng bước](#danh-muc) · [Mục lục chuyên sâu](#thu-vien)

Đếm theo từng khóa mà các phương thức `algorithms()` cung cấp cho [`LocalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/engine/LocalAlgorithms.java) và [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java). Có **29 mục OLTP và 24 mục OLAP**. Chuỗi `kout` có mặt ở cả hai, nên có 52 chuỗi phân biệt khi bỏ tên nhóm. Các biến thể cùng dùng một lõi và các thao tác đếm cũng được tính ở bảng này. Không dùng 53 làm số công trình thuật toán độc lập hay số màn hình giao diện.

### 26.1. Cách đọc một mục trong hai phút

Tìm tên chính xác, giữ nguyên chữ hoa thường → xem method reference hoặc lambda sau khóa → mở phương thức → tìm các lệnh đọc `Params` (bản cũ, `algorithm/params/Params.java`) → kiểm tra cấu trúc dữ liệu và điều kiện dừng → tìm lớp tạo kết quả → mở test đối chiếu. Tên có hậu tố `_post` là **khóa trong bảng đăng ký**. Kiểm tra riêng hợp đồng controller trước khi suy ra HTTP method và URL.

### 26.2. OLTP, xuất phát từ vài đỉnh

| Nhóm mã | Khóa đã đăng ký | Điều cần hiểu và test nên mở |
|---|---|---|
| [`Neighborhood`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/Neighborhood.java) | `kout`, `kout_post`, `kneighbor`, `kneighbor_post`, `egonet` | Phân biệt đúng k bước, trong k bước, hay cả vùng và các cạnh nối bên trong. Thử `nearest`. [Test vùng lân cận](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| `Counting` (bản cũ, `algorithm/oltp/Counting.java`) | `count` | Đếm cạnh đi được ở bước cuối, xem tùy chọn cộng các bước trước, giới hạn bộ nhớ tránh lặp. |
| [`CommonNeighbors`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/CommonNeighbors.java) | `sameNeighbors`, `sameNeighbors_post`, `sameneighborsbatch`, `jaccardSimilarity`, `jaccardSimilarity_post`, `adamicadar`, `resourceallocation` | Giao tập, tỉ lệ giao trên hợp, giảm ảnh hưởng của trung gian phổ biến. [Test điểm tương tự](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| [`Similarity`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/Similarity.java) | `fusiformsimilarity` | Gom theo đích có nhiều hàng xóm chung với nguồn, theo dõi ngưỡng chọn. [Test hình con thoi](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| `Paths` (bản cũ, `algorithm/oltp/Paths.java`) | `shortestPath`, `allshortestpaths`, `multinodeshortestpath`, `paths`, `advancedPaths` | Một nghiệm, nhiều nghiệm, nhiều cặp hay liệt kê đường. So chi phí tìm với chi phí trả kết quả. [Test đường đi](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| [`WeightedPaths`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) | `weightedshortestpath`, `singlesourceshortestpath` | Dijkstra dừng ở một đích hoặc tiếp tục cho các đỉnh gần nhất. [Test có trọng số](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| [`PatternPaths`](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/PatternPaths.java) | `customizedpaths`, `templatepaths`, `customizedcrosspoints` | Mỗi tầng có thể quy định bước khác nhau. Vẽ thủ công đường theo mẫu trước khi tìm điểm giao. [Test mẫu](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| `Shapes` (bản cũ, `algorithm/oltp/Shapes.java`) | `rings`, `rays`, `crosspoints` | Vòng, đường tỏa tới cuối và điểm hai phía đều đi tới. Chú ý giới hạn trên tổng độ dài. [Test hình đường đi](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |
| `Ranks` (bản cũ, `algorithm/oltp/Ranks.java`) | `personalrank`, `neighborrank` | Gợi ý trên hai loại đỉnh hoặc lan điểm theo lớp. Đọc lý do loại gợi ý đã nối trực tiếp. [Test xếp hạng](../graph-server/src/test/java/vn/graphplatform/algorithm/oltp/LocalAlgorithmsTest.java). |

Ở đường này `Walker` (bản cũ, `algorithm/oltp/engine/Walker.java`) bọc view có giới hạn và dung lượng duyệt. `Step` (bản cũ, `algorithm/oltp/engine/Step.java`) mô tả bước, `Trail` (bản cũ, `algorithm/oltp/engine/Trail.java`) giữ đường theo cạnh và `Result` (bản cũ, `algorithm/oltp/engine/Result.java`) chuyển kết quả sang dạng trình bày. Ví dụ, thay đổi điều kiện cạnh nên xem Step trước. Việc thay đổi cách vẽ kết quả có thể giải quyết ở Result mà giữ nguyên thuật toán.

### 26.3. OLAP, tính nền

| Nhóm mã | Khóa đã đăng ký | Cấu trúc và đối chứng |
|---|---|---|
| `Counts` (bản cũ, `algorithm/olap/Counts.java`) | `vertex_count`, `edge_count` | Đếm theo nhãn qua `job.read`. Đọc điều kiện bỏ nhãn cạnh cha. Không cần nạp cả CSR. |
| [`Distances`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/path/Distances.java) | `sssp`, `kout`, `depth` | BFS đơn nguồn theo hướng, trong số bước tối đa, hoặc đánh tầng từ rìa từng thành phần. [Test khoảng cách](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`PageRank`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java) | `pagerank`, `ppr` | Xác suất, vector, tiêu chí hội tụ. [Test PageRank](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`Centrality`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/Centrality.java) | `degree`, `closeness_centrality`, `betweenness_centrality`, `stress_centrality`, `eigenvector_centrality` | Đếm, BFS nhiều nguồn, Brandes, lặp vector. [Test centrality](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`Components`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Components.java) | `wcc`, `scc` | Union-Find và Tarjan. [Test liên thông](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| `Labels` (bản cũ, `algorithm/olap/Labels.java`) | `lpa`, `slpa` | Bỏ phiếu một nhãn hoặc lưu nhiều nhãn. [Test truyền nhãn](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`Louvain`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Louvain.java) | `louvain` | Tăng modularity rồi gộp nhóm. [Test cộng đồng](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`Triangles`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java) | `triangle_count`, `clustering_coefficient`, `kcore`, `jaccard` | Mạng đơn vô hướng, giao danh sách, loại theo bậc. [Test cấu trúc cục bộ](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| `Chains` (bản cũ, `algorithm/olap/Chains.java`) | `cycle_detection`, `links` | Chu trình tránh đếm lại, đường thỏa điều kiện hai đầu và thứ tự thuộc tính cạnh. [Test vòng](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java) và [test chuỗi](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |
| [`SubgraphMatch`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/structure/SubgraphMatch.java) | `subgraph_match` | Dùng `job.match`, đỉnh có tên trong mẫu phải nhận ID phân biệt. [Test khớp mẫu](../graph-server/src/test/java/vn/graphplatform/algorithm/olap/GlobalAlgorithmsTest.java). |

### 26.4. Ba bẫy dễ gặp

- **Cùng tên, phạm vi khác.** OLTP `kout` chọn lớp độ sâu yêu cầu, còn OLAP `kout` dùng BFS đến tối đa `job.maxStep()` và mặc định BOTH. Chọn Dung, hướng OUT, k = 2. Bình ở đúng tầng 2, An ở tầng 1 cũng nằm trong phạm vi 2. Xem quy ước trả đỉnh nguồn của mỗi lớp.
- **Cùng yêu cầu đơn nguồn, thước đo khác.** `sssp` bên OLAP là khoảng cách theo số bước. `singlesourceshortestpath` bên OLTP hỗ trợ tổng trọng số. Dùng ví dụ 10, 2, 3 ở chương 23 để phát hiện gọi sai nhánh.
- **Một số bài dùng engine truy vấn.** [`SubgraphMatch`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/structure/SubgraphMatch.java#L19) chuyển mẫu cho `job.match`. Mẫu `(a)-[r]->(b)` trên năm người cho bốn ánh xạ. Một self-loop bổ sung không thỏa điều kiện a và b khác nhau. `subgraph.max_results` mặc định 1.000. Để biết còn kết quả hay không, code kiểm tra thêm một ứng viên hợp lệ sau khi đã đủ.

### 26.5. Thử đọc một thuật toán chưa học trên lớp

`Chains` (bản cũ, `algorithm/olap/Chains.java#L58`) chọn điểm đầu đại diện để cùng một chu trình không xuất hiện dưới ba phép xoay. Với An → Bình → Chi → An, bắt đầu ở Bình chỉ là xoay của cùng vòng. `Chains` (bản cũ, `algorithm/olap/Chains.java#L84`) ước tính số bước quay về gốc, loại nhánh không thể khép trong độ sâu còn lại. `Chains` (bản cũ, `algorithm/olap/Chains.java#L148`) còn có thể so thuộc tính dọc đường. Thử chuỗi mốc 09:00 → 09:05 → 08:59. Cả ba cạnh tồn tại nhưng chuỗi không thỏa tăng dần thời gian. Luyện xác định phần nào là điều kiện trên một cạnh và phần nào cần nhớ giá trị của bước trước.

[↑ Mục lục](#muc-luc) · [Ôn bài 26](#danh-muc) · [Chương 27 →](#sau-27)

---

<a id="sau-27"></a>

## Chương 27 · Kết nối file, JDBC, WebHDFS, đồ thị và Kafka qua một luồng ETL

[← Bài 27 từng bước](#tich-hop) · [Mục lục chuyên sâu](#thu-vien)

### 27.1. Một hợp đồng chung, năm kiểu nguồn

ETL là lấy dữ liệu, biến đổi theo quy tắc và nạp vào đích. [`Source<C>`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/Source.java) giúp viết adapter theo kiểu cấu hình C. `validate` kiểm tra cấu hình trước khi mở, `open` kết nối thực tế và trả [`RowReader`](../graph-server/src/main/java/vn/graphplatform/ingest/format/RowReader.java). Tầng sau chỉ cần biết cột, dòng kế, vị trí, phần trăm, tín hiệu đã ghi và cách đóng. Một giá trị null từ `next` có thể là hết nguồn hữu hạn hoặc tạm thời chưa có bản tin trong chế độ live. Đọc hợp đồng trước khi viết vòng lặp.

| Nguồn | Đường kết nối và vị trí đọc tiếp | Điều dễ sai khi thử lại |
|---|---|---|
| [`FileSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/FileSource.java) | Mã upload → Path → InputStream → bộ đọc định dạng. Tiếp tục theo số dòng. | Sửa nội dung file giữa hai lượt, nhầm một bản ghi CSV nhiều dòng với dòng vật lý. |
| [`DatabaseSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/DatabaseSource.java) và [`DatabaseReader`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/DatabaseReader.java) | JDBC → truy vấn có thứ tự → ResultSet → các dòng. Tiếp tục sau bộ khóa cuối. | Khóa không duy nhất, kiểu tham số sai hoặc nguồn thay đổi giữa các lần đọc. Không khóa thì không có cách đánh dấu tin cậy ở đây. |
| [`HdfsSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/HdfsSource.java) | WebHDFS qua HTTP, NameNode chỉ tới DataNode. Duyệt file theo tên, vị trí gồm tên và số dòng. | File ẩn, `_SUCCESS`, đổi tên hoặc địa chỉ chuyển hướng. Code hiện chưa hỗ trợ Kerberos cho nhánh này. |
| [`GraphSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/GraphSource.java) | Đọc một nhãn đồ thị khác trong cùng không gian, từng phần 500, đánh dấu ID cuối. | Mỗi phần có snapshot riêng. Cần xét quyền, thay đổi giữa các phần và cách liên hệ ID hai đồ thị. |
| [`KafkaSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) | Kafka Consumer, một vị trí cho từng partition. | Topic thay đổi, bản tin cũ hết hạn, vị trí đã poll vượt vị trí đã xử lý. |

**Ví dụ phân trang JDBC.** Nếu khóa có hai cột `(ngay, id)` và mốc cuối là (24, 8), điều kiện đọc tiếp cần lấy cả (24, 9) và (25, 1). Viết giả mã SQL sau rồi tìm cách dựng điều kiện ở [`DatabaseReader`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/DatabaseReader.java). Cả hai dấu hỏi đầu nhận 24, dấu cuối nhận 8.

```sql
SELECT ngay, id, ten
FROM nguoi
WHERE ngay > ? OR (ngay = ? AND id > ?)
ORDER BY ngay, id
```

Nếu hai hàng có cùng bộ khóa và lô dừng ở hàng đầu, toán tử lớn hơn sẽ bỏ qua hàng còn lại. Đó là lý do cần thứ tự ổn định, khóa duy nhất và cách xử lý giá trị thiếu. So với phân trang OFFSET ở API chương 13, người nhập có mốc cuối rõ ràng và muốn tiếp tục tuần tự.

### 27.2. Biến từng dòng thành đỉnh và cạnh

Giả sử có dữ liệu học tập sau. Đây là hình dung về cột đầu vào, cần khai báo mapping tương ứng trước khi nhập.

```csv
ten,tuoi,quen
An,20,Bình
Bình,20,Chi
Chi,20,An
Dung,20,An
Em,20,
```

[`Mapping`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Mapping.java) mô tả lấy cột nào làm ID, thuộc tính và hai đầu. [`RowWriter`](../graph-server/src/main/java/vn/graphplatform/ingest/load/RowWriter.java) áp dụng mapping qua GraphEditor. Dòng An tham chiếu Bình ở dòng sau. Nếu tạo cạnh ngay, Bình có thể chưa tồn tại. [`Importer`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java) hỗ trợ lượt VERTICES rồi EDGES trên nguồn đọc lại được. Mốc `to` giúp lượt sau không đọc vượt đoạn của lượt đầu. Với nguồn không quay lại được cần xử lý trong BOTH và đảm bảo đầu mút có sẵn hoặc có trong dữ liệu ghi phù hợp. Xác định quy tắc cho ô quen trống của Em trước khi dự đoán số dòng lỗi.

Trong [`write`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java), `holdNote` và `checkMine` đối chiếu lần chạy. [`Splitter`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Splitter.java) tìm các dòng có thể cùng sửa một đối tượng để đưa vào một phần, giữ thứ tự trong nhóm. Việc so trên giá trị văn bản có thể bỏ sót hai cách viết quy về cùng số. Nếu có xung đột buộc thử lại, lần sau dùng một luồng. Dòng lỗi được xác định theo đúng đối tượng Row bằng IdentityHashMap, nên hai dòng trùng nội dung vẫn có thể được phân biệt.

Phân biệt ba loại giới hạn. Số dòng mỗi phần dự kiến là 1.000. Số luồng tối đa dựa trên nửa số CPU và chặn trong khoảng 1 đến 8. Còn có giới hạn tổng độ dài dữ liệu của một đợt. Một lô chỉ có vài dòng rất dài vẫn có thể cần nhiều bộ nhớ. Xem [`SplitterTest`](../graph-server/src/test/java/vn/graphplatform/ingest/load/SplitterTest.java), [`DatabaseReaderTest`](../graph-server/src/test/java/vn/graphplatform/ingest/connector/DatabaseReaderTest.java) và [`HdfsSourceTest`](../graph-server/src/test/java/vn/graphplatform/ingest/connector/HdfsSourceTest.java).

### 27.3. Kafka, ETL và khả năng chạy tiếp

[`KafkaSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) dùng Kafka Clients trực tiếp. Theo dõi `assign`, `seek`, `poll` và `position`. Sau khi đọc bản tin offset 42 của partition 0, vị trí kế tiếp của partition đó là 43. Partition 1 có vị trí riêng.

[`Importer.write`](../graph-server/src/main/java/vn/graphplatform/ingest/load/Importer.java) lấy trạng thái cũ bằng `holdNote`, ghi các dòng, ghi vị trí tiếp theo qua `editor.note` trong cùng lần `graphs.write`. Sau đó mới gọi `reader.written()` và [`commitAsync`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java). Khi mở lại, reader dùng vị trí đã lưu của công việc để `seek`. Nếu một bản tin đã hết hạn trên broker, code còn kiểm tra khoảng bị bỏ lỡ.

**Bài tập.** Vẽ ba thời điểm dừng là trước khi ghi, sau khi RocksDB commit nhưng Kafka chưa nhận offset, và sau cả hai. Cho mỗi thời điểm, ghi rõ vị trí phục hồi, số dòng trong đồ thị và file lỗi. Đọc `live` (bản cũ, `ingest/job/KafkaSourceTest.java#L139`), `lostMessages` (bản cũ, `ingest/job/KafkaSourceTest.java#L194`) và [`ErrorFile.write`](../graph-server/src/main/java/vn/graphplatform/ingest/load/ErrorFile.java#L60). Chỉ kết luận về tính không lặp trong phạm vi luồng đã được kiểm chứng.

### 27.4. Đáp án cho tình huống offset

Giả sử partition 0 có mốc bền 42 và partition 1 có mốc 7. Đọc đúng bản tin 42 ở partition 0, hợp lệ, tạo một đỉnh mới, không có lỗi. Mốc mới mong muốn là `{0: 43, 1: 7}`. Giữ nguồn, mapping và mã công việc có thể tiếp tục như cũ.

| Điểm dừng | Mốc trong kho cho partition 0 | Đồ thị | Khi mở lại |
|---|---:|---|---|
| Trước commit kho | 42 | Chưa có đỉnh mới | Đọc lại 42 nếu broker vẫn còn |
| Đã commit kho, broker chưa nhận commit | 43 | Thêm một đỉnh | Mở từ mốc đã lưu trong kho, tránh tạo lần hai |
| Cả hai đã xong | 43 | Thêm một đỉnh | Tiếp tục ở 43 |

Với bản tin lỗi, xét thêm `State.errors`. [`ErrorFile`](../graph-server/src/main/java/vn/graphplatform/ingest/load/ErrorFile.java) ghi tiếp tại kích thước tương ứng với mốc cũ. Khi thử lại, cần kiểm tra nội dung và độ dài file, không chỉ đếm bản ghi SQL. Nếu broker đã xóa cả đoạn, [`KafkaSource`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/KafkaSource.java) tạo dòng báo khoảng bị mất. Không có checkpoint nào tự phục hồi được nội dung đã bị xóa ở nguồn.

**Tự kiểm bằng thuật ngữ.** At-least-once cho phép xử lý lặp. Idempotent nghĩa là áp dụng lại cùng thao tác vẫn cho cùng trạng thái cần quan sát. Ghi đè tuổi bằng 20 hai lần có tính chất này đối với giá trị tuổi. Tăng tuổi thêm 1 hai lần thì không. Phân tích từng tác dụng phụ trước khi phát biểu bảo đảm cho cả pipeline.

### 27.5. Đặt các thư viện Spring vào đúng chỗ

Đối chiếu [KafkaConsumer của Apache Kafka](https://kafka.apache.org/41/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html) với [`@KafkaListener` của Spring Kafka](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/listener-annotation.html). Ở dự án này adapter điều khiển vị trí theo công việc. Với listener container, câu hỏi mới là ai quản lý vòng poll, khi nào xác nhận record và khi nào thử lại. [Spring Batch xử lý theo chunk](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing.html) cho mẫu đối chiếu Reader → Processor → Writer. Hãy thử ánh xạ `RowReader`, `Mapping`, `RowWriter` và `State` rồi chỉ ra phần không tự chuyển theo, đặc biệt giao dịch nhiều phần trong RocksDB.

**Bài thiết kế.** Đề xuất một adapter đọc JSON Lines từ file thử cục bộ. Chốt mốc là số bản ghi hoàn chỉnh, định nghĩa dòng cuối không có xuống dòng, file trống và một dòng JSON hỏng. Viết test đọc hai dòng, đóng, mở lại rồi đọc phần còn lại. So kết quả nối hai lần với đọc một lượt. Đây là bài mở rộng, chưa thêm nguồn thứ sáu vào dự án.

[↑ Mục lục](#muc-luc) · [Ôn bài 27](#tich-hop) · [Chương 28 →](#sau-28)

---

<a id="sau-28"></a>

## Chương 28 · Spring AI, Lucene, tìm kiếm kết hợp, SSE và MCP

[← Bài 28 từng bước](#ai) · [Mục lục chuyên sâu](#thu-vien)

<a id="tep-ai"></a>

### 28.1. Bốn file .txt trong thư mục ai được gọi ở đâu?

Các file sau là tài nguyên văn bản cho chương trình. Muốn biết một file điều khiển việc gì, bắt đầu từ nơi Java đọc nội dung và nhìn kiểu đầu ra mong đợi.

| File | Nơi gọi trong mã | Bước sử dụng và đầu ra |
|---|---|---|
| [schema.txt](../graph-server/src/main/resources/ai/schema.txt) | [SchemaSuggester](../graph-server/src/main/java/vn/graphplatform/ai/extract/application/SchemaSuggester.java) | Đọc văn bản mẫu, gợi ý loại đỉnh, loại cạnh và trường dữ liệu để người dùng xem. Đề xuất chưa tạo schema. |
| [plan.txt](../graph-server/src/main/resources/ai/plan.txt) | [AnswerService.plan](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java#L199) | Làm rõ câu hỏi theo hội thoại trước và tìm tên cần tra cứu. Đây là bước chuẩn bị tìm nguồn. |
| [query.txt](../graph-server/src/main/resources/ai/query.txt) | [QueryWriter.prepare](../graph-server/src/main/java/vn/graphplatform/ai/ask/application/QueryWriter.java#L96) | Ghép lời hướng dẫn, ngôn ngữ và phần schema người dùng được xem để đề nghị một câu Cypher hoặc Gremlin. |
| [mcp.txt](../graph-server/src/main/resources/ai/mcp.txt) | [McpConfig.instructions](../graph-server/src/main/java/vn/graphplatform/ai/mcp/McpConfig.java#L16) | Cung cấp lời hướng dẫn dùng công cụ cho phía kết nối MCP. Quyền thật còn phụ thuộc mã xử lý. |

**Thử đọc một lời gọi.** Ở [AiOptions.prompt](../graph-server/src/main/java/vn/graphplatform/ai/gateway/application/AiOptions.java#L32), nếu có bản tùy chỉnh trong SQL thì lấy bản ấy. Nếu không có, `orElseGet` mới gọi hàm lấy nội dung mặc định. Với `Prompt.QUERY`, tên chuyển thành `query`. [AiOptions.text](../graph-server/src/main/java/vn/graphplatform/ai/gateway/application/AiOptions.java#L74) ghép đường dẫn `/ai/query.txt`, lấy InputStream từ classpath, giải mã UTF-8 rồi bỏ khoảng trắng ở hai đầu. Ở McpConfig, lời gọi trực tiếp `text("mcp")` đi thẳng tới tài nguyên.

**Tự kiểm.** Sửa file query.txt mà nội dung gửi đi vẫn cũ, nên xem gì trước? Ở bản luyện tập, kiểm tra giá trị tùy chỉnh trong SQL, file đã được build vào classpath hay chưa và người gọi có thật sự dùng nhánh tạo truy vấn không. Đừng dùng tên file để suy ra bốn lời hướng dẫn lúc nào cũng chạy nối tiếp nhau. Đọc các điều kiện ở nơi gọi để xác định đường đi.

### 28.2. Theo một câu hỏi cụ thể

Giả sử câu hỏi là “Dung có thể đến Chi qua những ai, và tài liệu nào mô tả quan hệ quen?”. Phần đường đi có đáp án kiểm chứng được bằng chương 23. Phần mô tả cần đoạn tài liệu thực sự tồn tại. Khi chưa có tài liệu, câu trả lời đúng phải biểu đạt thiếu nguồn. Đừng lấy một câu trôi chảy của mô hình làm phép thử tính đúng của đường đi.

```text
file → đọc và chuẩn hóa → đoạn văn trong SQL → tính vector theo lô
                                    ↓                 ↓
                             chỉ mục Lucene từ khóa và vector
câu hỏi → lập kế hoạch → tìm trong đồ thị và tài liệu → danh sách nguồn
                                                     ↓
                                            mô hình → các sự kiện SSE
```

### 28.3. Spring AI, Lucene, RAG, SSE và MCP

| File | Kiến thức cần rút ra |
|---|---|
| `Models` (bản cũ, `ai/model/Models.java`) | `ChatModel` và `EmbeddingModel`, phân biệt schema với dữ liệu, `BeanOutputConverter<T>` cho đầu ra có cấu trúc, xử lý kết quả sai mẫu, giới hạn lượt gọi và chuẩn hóa vector. |
| [`ModelClients`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/integration/ModelFactory.java) | Builder, cấu hình provider, cache client, timeout, retry, phương án gọi đơn giản khi provider thiếu tùy chọn và đo token bằng Micrometer. |
| [`Thoughts`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/integration/ReasoningFilter.java) | Máy trạng thái nhỏ xử lý văn bản đến từng phần. Không thể giả định một thẻ mở hoặc đóng luôn nằm trọn trong một lần nhận. |
| [`DocumentIndex`](../graph-server/src/main/java/vn/graphplatform/ai/document/integration/DocumentIndex.java), [`DocumentSearch.search`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentSearch.java#L44) | Lucene cho tìm từ khóa và vector. Reciprocal Rank Fusion cộng điểm theo thứ hạng, mỗi danh sách đóng góp `1 / (60 + hạng)`. Một đoạn đứng nhất và thứ ba nhận `1/61 + 1/63`. |
| [`AnswerService`](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java) | RAG, tức là tìm dữ liệu liên quan trước khi tạo câu trả lời. Theo dõi chỗ lập kế hoạch, tìm từ đồ thị và tài liệu, ghép nguồn rồi gọi mô hình. |
| [`EventStream`](../graph-server/src/main/java/vn/graphplatform/web/api/EventStream.java), [`StreamTest`](../graph-server/src/test/java/vn/graphplatform/ai/answer/StreamTest.java) | Spring MVC `SseEmitter` gửi dần sự kiện qua HTTP. Sau khi bắt đầu trả dữ liệu, lỗi có thể phải gửi dưới dạng sự kiện. |
| [`GraphTools`](../graph-server/src/main/java/vn/graphplatform/ai/mcp/GraphTools.java), [`McpTest`](../graph-server/src/test/java/vn/graphplatform/ai/mcp/McpTest.java) | Công bố công cụ MCP, kiểu tham số, quyền của người gọi và quy trình đề xuất thay đổi có xét duyệt. |

**Bài thử đã chạy.** Với chuỗi `<think>x</think>OK`, tạo một đối tượng `Thoughts` mới cho từng cách cắt chuỗi thành hai phần. Gọi `pass` hai lần rồi ghép kết quả. Cả **19 vị trí cắt**, kể cả hai đầu, đều cho `OK`. Mở rộng bằng cách cắt thành ba phần và thêm trường hợp không có thẻ. Xem `dropsThoughts` (bản cũ, `ai/ModelsTest.java#L114`). Các kiểm thử dùng [`FakeModel`](../graph-server/src/test/java/vn/graphplatform/ai/FakeModel.java) nên có thể luyện mà không gửi dữ liệu tới mô hình thật.

### 28.4. Đường nạp tài liệu

1. [`TextReader`](../graph-server/src/main/java/vn/graphplatform/ai/document/integration/TextReader.java) xem chữ ký file, dùng PDFBox cho PDF, đọc XML bên trong DOCX hoặc giải mã văn bản. Chuẩn hóa Unicode NFC và xuống dòng. File scan chỉ có ảnh cần nhận dạng chữ trước. Bài Java ở đây là byte, charset, ZIP, XML và tự đóng tài nguyên.
2. [`TextSplitter`](../graph-server/src/main/java/vn/graphplatform/ai/document/domain/TextSplitter.java) dùng cỡ mục tiêu 1.200 ký tự và tham số chồng lấn 200, cố giữ câu trọn vẹn. Đây là tham số cắt văn bản Java, khác số token mô hình. Nếu một định nghĩa nằm vắt qua ranh giới, chồng lấn có thể giữ đủ ngữ cảnh ở một đoạn. Đổi lại, các kết quả gần nhau dễ lặp.
3. [`ChunkRepository`](../graph-server/src/main/java/vn/graphplatform/ai/document/persistence/ChunkRepository.java) lưu đoạn trong SQL. [`DocumentTask`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentTask.java) tính vector ở nền theo nhóm tối đa 32, ghi dần để phần đã xong có thể dùng lại. Embedding biến đoạn thành vector số dùng so độ gần. Thay mô hình có thể đổi cả số chiều lẫn ý nghĩa của trục, nên cần theo dõi mô hình đã dùng khi tìm.
4. [`DocumentIndex`](../graph-server/src/main/java/vn/graphplatform/ai/document/integration/DocumentIndex.java) xem Lucene là bản sao để tìm nhanh, so phiên bản tài liệu với SQL để cập nhật. Đọc cách tách từ theo cặp âm tiết tiếng Việt, âm tiết có dấu và dạng bỏ dấu. Câu hỏi “quan he” và “quan hệ” là phép thử tốt cho nhánh này.

**Ba thứ hay bị gọi lẫn là graph.** Các đỉnh và cạnh nghiệp vụ lưu trong RocksDB. Mạng CSR là biểu diễn tạm phục vụ phép tính. [HNSW trong Lucene](../graph-server/src/main/java/vn/graphplatform/ai/document/integration/DocumentIndex.java) hỗ trợ tìm vector lân cận gần đúng, với cấu trúc liên kết phục vụ tìm kiếm ở nhiều tầng. “Đoạn văn gần nghĩa” không chứng minh hai người trong dữ liệu có cạnh nối.

### 28.5. Tính điểm kết hợp RRF

Giả sử tìm theo từ trả X, Y, Z. Tìm theo vector trả Y, W, X. Danh sách bắt đầu ở hạng 1. Mỗi lần xuất hiện nhận điểm nghịch đảo 60 cộng hạng ở mẫu số.

| Đoạn | Theo từ | Theo vector | Điểm xấp xỉ |
|---|---:|---:|---:|
| Y | 1/62 | 1/61 | 0,032522 |
| X | 1/61 | 1/63 | 0,032266 |
| W | 0 | 1/62 | 0,016129 |
| Z | 1/63 | 0 | 0,015873 |

[`fuse`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentSearch.java#L78) dùng `Map.merge` cộng theo ID đoạn, sắp điểm giảm dần rồi theo ID khi hòa. Mỗi nhánh tìm ban đầu lấy tối đa 40. Cách kết hợp theo hạng tránh cộng trực tiếp hai thang điểm khác đơn vị. Nếu dịch vụ embedding chưa dùng được, [`DocumentSearch`](../graph-server/src/main/java/vn/graphplatform/ai/document/application/DocumentSearch.java) vẫn có thể dùng từ khóa, kèm lý do. Kiểm tra nguồn tìm được và thứ hạng trước khi đổi prompt.

### 28.6. Từ kết quả tìm đến kết nối với người dùng

[`AnswerService`](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java) có nhánh trò chuyện trực tiếp. Khi cần truy xuất, code lập kế hoạch, tìm theo truy vấn, theo tên hoặc tài liệu tùy mode. Trong [`search`](../graph-server/src/main/java/vn/graphplatform/ai/answer/application/AnswerService.java#L238), mỗi công việc được bọc bởi `CurrentUser.carry` và gửi cho executor sử dụng virtual thread. Theo dõi ba việc độc lập, thời gian đợi Future, ghi chú lỗi từng nguồn và dữ liệu mà `Sends.DATA` cho phép đưa vào yêu cầu. Việc có thể đọc đồ thị và việc được gửi nội dung tới nhà cung cấp mô hình là hai quyết định riêng.

[`EventStream`](../graph-server/src/main/java/vn/graphplatform/web/api/EventStream.java) dùng SSE. Hãy ghi thứ tự sự kiện `step`, `sources` và `delta` trong test, xét nhánh không tìm thấy tài liệu và nhánh người nhận ngắt giữa chừng. Khi một phản hồi đã phát một phần, người nhận cần phân biệt đã kết thúc, có lỗi và mất kết nối. Với dữ liệu tiếng Việt, phân biệt ranh giới byte UTF-8, ranh giới chuỗi Java và ranh giới sự kiện.

[`McpConfig`](../graph-server/src/main/java/vn/graphplatform/ai/mcp/McpConfig.java) cung cấp cấu hình Spring cho Model Context Protocol. [`AiOptions`](../graph-server/src/main/java/vn/graphplatform/ai/gateway/application/AiOptions.java) cho biết quyền mở cổng trợ lý ngoài mặc định tắt. [`McpGate`](../graph-server/src/main/java/vn/graphplatform/ai/mcp/McpGate.java) và [`GraphTools`](../graph-server/src/main/java/vn/graphplatform/ai/mcp/GraphTools.java) là nơi đọc tiếp để hiểu ai gọi, công cụ nhận gì, loại thao tác nào tạo đề xuất và cách ghi nhận hoạt động. Một lời đề xuất thay đổi chưa đồng nghĩa với việc đồ thị đã được ghi.

**Bài thực hành không cần khóa dịch vụ.** Chạy `mvn "-Dtest=DocumentTest,AnswerTest,ModelsTest,StreamTest,McpTest" test` trên cấu hình test. Thử phân loại lỗi thành không có đoạn liên quan, thiếu quyền, lỗi mô hình, phản hồi sai kiểu và mất kết nối. Tách test truy xuất khỏi test sinh câu trả lời. Đọc thêm [RAG trong Spring AI](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html) rồi so với các bước tự tổ chức trong AnswerService.

[↑ Mục lục](#muc-luc) · [Ôn bài 28](#ai) · [Chương 29 →](#sau-29)

---

<a id="sau-29"></a>

## Chương 29 · Kiểm thử, điều tra khi JVM chưa thoát và đo hiệu năng

[← Bài 29 từng bước](#kiem-thu) · [Mục lục chuyên sâu](#thu-vien)

### 29.1. Chọn phạm vi nhỏ nhất trả lời được câu hỏi

Một unit test cho `TimDuong.tim` chỉ cần Map đầu vào. Bài WiringTest cần một ApplicationContext nhỏ để chứng minh Spring cấp phụ thuộc. Bài HanhTrinhTest cần Boot, SQL, RocksDB và engine truy vấn. Test HTTP cần thêm filter, controller và JSON. Nếu mọi bài đều khởi động đầy đủ, vòng phản hồi chậm và khó biết lỗi xuất phát ở mức nào.

1. **Arrange.** Chuẩn bị một đồ thị tối thiểu. Ghi rõ hướng, đỉnh cô lập, quyền và mốc thời gian nếu có TTL. Cô lập dữ liệu mỗi ca.
2. **Act.** Thực hiện một hành vi quan trọng, ví dụ sửa tuổi của An. Giữ công cụ đo tách khỏi thao tác được đo.
3. **Assert.** Kiểm tra giá trị trả về, trạng thái đọc lại, tác dụng phụ và tài nguyên được đóng. So tập khi thứ tự không thuộc hợp đồng. So số thực với ngưỡng. Kiểm tra loại lỗi và dữ liệu sau lỗi.
4. **Đối chứng.** Dùng cách chậm, rõ nghĩa và độc lập. Ví dụ liệt kê mọi bộ ba đỉnh để đếm tam giác cho V nhỏ, so với hai con trỏ. Dùng lại chính hàm tối ưu trong phần tính expected sẽ che cùng một lỗi.

Với JUnit Jupiter, `@BeforeEach` cho dữ liệu mới mỗi bài, `@AfterEach` dọn sau bài, `@ParameterizedTest` chạy cùng quy tắc trên nhiều bộ tham số. AssertJ cho chuỗi kiểm tra kiểu `assertThat(...).containsExactly(...)`. MockMvc mô phỏng request qua Spring MVC. Mockito hữu ích để điều khiển một cộng tác viên như client bên ngoài trả timeout, còn tính đúng của khóa database cần thử trên hệ quản trị đích. [`FakeModel`](../graph-server/src/test/java/vn/graphplatform/ai/FakeModel.java) là ví dụ dùng đối tượng thử thay dịch vụ thật.

### 29.2. Chọn bài test theo kỹ năng

| Muốn luyện | Lệnh chọn test chạy trong graph-server | Quan sát |
|---|---|---|
| Java thuần | `mvn "-Dtest=BytesTest,FormatTest" test` | Biên số, byte, Unicode, CSV và JSON. |
| API và nhập liệu | `mvn "-Dtest=IngestApiTest#importsAFile" test` | Tải file, xem trước, ánh xạ, nhập, xử lý lỗi và xuất lại. |
| SQL và rollback | `mvn "-Dtest=GraphServiceTest" test` | Cạnh tranh khi tạo đồ thị, quota và dọn tài nguyên. |
| Quyền | `mvn "-Dtest=AllowTest,PermissionTest" test` | Phương thức có khai báo quyền và dữ liệu trả về có đúng quyền không. |
| Kiến trúc | `mvn "-Dtest=ModuleTest" test` | Luật phụ thuộc, vòng gọi và quy ước thư mục. |
| Thuật toán | `mvn "-Dtest=GlobalAlgorithmsTest#pageRank" test` | Đối chiếu kết quả với một cách tính độc lập. |
| Phục hồi | `mvn "-Dtest=RestartTest,TogetherTest" test` | Dữ liệu sau khi mở lại ứng dụng và khi dừng tiến trình con giữa lần ghi. |

[`AppTest`](../graph-server/src/test/java/vn/graphplatform/support/AppTest.java) gộp `@SpringBootTest`, `@AutoConfigureMockMvc`, profile test và JUnit extension. [`PortTest`](../graph-server/src/test/java/vn/graphplatform/support/PortTest.java) dùng cổng ngẫu nhiên. [`RandomOperationsTest`](../graph-server/src/test/java/vn/graphplatform/graphdata/RandomOperationsTest.java) kiểm tra tính nhất quán sau nhiều thao tác. [`RandomPatternTest`](../graph-server/src/test/java/vn/graphplatform/query/cypher/RandomPatternTest.java) so kết quả ghép mẫu khi thay đổi cách duyệt. Mỗi loại kiểm thử trả lời một câu hỏi khác nhau. Số ca chạy qua không cho biết tỷ lệ dòng hoặc nhánh đã được thực thi.

### 29.3. Chạy lại các ví dụ trong giáo trình

**Chọn đúng nơi chạy.** Có sáu lớp Java chạy trực tiếp với JDK và năm lớp JUnit cần classpath Maven. Mỗi khối dưới đây được xác định bằng tên lớp. Các trích đoạn ngắn dùng để giải thích một phương thức không phải file độc lập.

| File và nơi lấy | Cách chạy | Kết quả tối thiểu cần thấy |
|---|---|---|
| [Chao.java](#jdk) | `javac -encoding UTF-8 Chao.java` rồi `java -cp . Chao` | Dung ở bản gốc |
| [DemCanh.java](#java) | `javac -encoding UTF-8 DemCanh.java` rồi `java -cp . DemCanh` | 2 |
| [DocCanh.java](#oop) | `javac -encoding UTF-8 DocCanh.java` rồi `java -cp . DocCanh` | Dung |
| [HangXom.java](#collections) | `javac -encoding UTF-8 HangXom.java` rồi `java -cp . HangXom` | 2 và 1 |
| [BuoiDau.java](#sau-03) và [TimDuong.java](#sau-23) | Đặt trong cùng thư mục, biên dịch cả hai rồi chạy từng lớp | 5 đỉnh, 4 cạnh. Ba đường trả về lần lượt có 4, 0, 1 phần tử. |
| [WiringTest](#sau-07), [ByteLabTest](#sau-16), [HanhTrinhTest](#sau-19) | Ba file ở `src/test/java/vn/graphplatform/lesson/` | Tiêm đúng phụ thuộc, đúng hex, rollback và đếm cạnh đúng |
| [DocTrangTest](#lab-trang) | File ở `src/test/java/vn/graphplatform/task/` | Phân trang không lặp và phân biệt trạng thái không hỗ trợ với trạng thái sai |
| [PhamViTest](#lab-quyen) | File ở `src/test/java/vn/graphplatform/compat/auth/rights/` | Chỉ cho sửa người và không làm đổi hai tập đầu vào |

**Chưa tạo file bài tập.** Chạy những bài đã có sẵn từ thư mục `graph-platform/graph-server` để xem luồng HTTP, phân quyền, nhập file và thuật toán.

```powershell
mvn "-Dtest=QueriesTest#jobs,RightsCompilerTest,DeclaredRightsTest#works,ApiTest#wholeWay,IngestApiTest#importsAFile,AlgorithmApiTest#local+global" test
```

**Đã tạo đủ năm lớp JUnit trên bản sao học tập.** Lệnh dưới chạy cả năm bài và các test đối chiếu có sẵn.

```powershell
mvn "-Dtest=DocTrangTest,PhamViTest,QueriesTest#jobs,RightsCompilerTest,DeclaredRightsTest#works,WiringTest,ByteLabTest,HanhTrinhTest,ApiTest#wholeWay,IngestApiTest#importsAFile,AlgorithmApiTest#local+global,ModuleTest,BytesTest,GlobalAlgorithmsTest,LocalAlgorithmsTest" test
```

**Kết quả kiểm tra bản tài liệu này ngày 24/12/2026.** Đã trích 11 lớp từ các khối mã trong file Markdown. Sáu chương trình Java thuần được biên dịch và chạy với JDK 25. Năm lớp JUnit cùng các test đối chiếu chạy trên bản sao của graph-server, dùng Maven ở chế độ offline vì máy đã có đủ thư viện. **48 ca đạt, 0 lỗi, 0 thất bại, 0 bỏ qua**, trong đó có 5 ca của giáo trình và 43 ca có sẵn. H2 áp dụng tám migration. Lượt này dùng chế độ một máy, chưa kiểm tra vận hành cụm Raft, PostgreSQL thật, nhà cung cấp AI hoặc đăng nhập công ty thật. Đọc kết quả của lượt kiểm tra cũ dưới đây như một bài điều tra độc lập, không cộng số ca hai lượt.

### 29.4. Lần chạy toàn bộ ở bản mã trước đó và sự cố khi dừng

Ở lượt đánh giá ban đầu ngày 24/12/2026, trước khi có package `store.bytes` và migration V8 trong workspace, đã chạy `mvn -o -B -ntp test` bằng JDK 25.0.5.1, Maven 3.10.3, dùng dependency đã có trên máy. Đối chiếu 56 báo cáo XML của Surefire. **753 ca được ghi nhận, 750 đạt, 3 bỏ qua, 0 thất bại và 0 lỗi ở các ca test.** Ba ca [`DatabaseSourceTest`](../graph-server/src/test/java/vn/graphplatform/ingest/connector/DatabaseSourceTest.java) yêu cầu cấu hình riêng cho PostgreSQL thật. Lần chạy này không kiểm chứng PostgreSQL thật, dịch vụ mô hình thật, giao diện hoặc thông lượng nêu trong tài liệu dự án.

**Vấn đề phát hiện khi JVM thoát.** Maven báo `BUILD SUCCESS` nhưng Surefire phải kết thúc JVM con sau 30 giây chờ thoát. Hiện tượng lặp lại khi chạy riêng [`QueryApiTest.runLater`](../graph-server/src/test/java/vn/graphplatform/query/web/QueryApiTest.java#L163) trong bản sao độc lập. Test xác nhận lịch sử chuyển sang `ASYNC_TASK_CANCELLED`. Trong cả hai thread dump, một worker vẫn chạy ở [`GremlinEngine.send`](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinEngine.java) trong `items.hasNext()`, còn Spring chờ khóa ghi tại [`GraphStore.close`](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java#L213). Khi chạy riêng, `TaskRunner` cũng báo còn một việc chưa dừng.

Đây là bằng chứng cho bài học về **hủy tác vụ và đóng tài nguyên**. Trạng thái hủy trong SQL và thời điểm worker thực sự thoát là hai điều kiện cần kiểm tra riêng. Đọc [`cancel`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskService.java#L175), [`Watcher`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryTask.java), [`step`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/QueryLimits.java), `Alarm` (bản cũ, `query/engine/Alarm.java`), [`stop`](../graph-server/src/main/java/vn/graphplatform/execution/runtime/RunningWorkRegistry.java#L89) và [`stop`](../graph-server/src/main/java/vn/graphplatform/task/application/TaskRunner.java). Bài tập là bổ sung điều kiện đợi có hạn, kiểm tra truy vấn tương ứng biến mất khỏi danh sách đang chạy, sau đó đóng context và quan sát JVM thoát bình thường. Không kết luận đây là deadlock chỉ dựa trên một lần chụp luồng.

### 29.5. Học đo lường

`Monitor.record` (bản cũ, `operations/monitor/Monitor.java#L50`) lấy mẫu định kỳ, tính số yêu cầu mỗi giây, thời gian trung bình và số lỗi từ chênh lệch bộ đếm. [`MemoryGuard`](../graph-server/src/main/java/vn/graphplatform/operations/monitor/application/MemoryGuard.java) minh họa quan sát áp lực heap. [`BackupService`](../graph-server/src/main/java/vn/graphplatform/operations/backup/application/BackupService.java) và [`BackupTest`](../graph-server/src/test/java/vn/graphplatform/operations/backup/application/BackupTest.java) cho thấy cách thử khôi phục khi có thao tác đồng thời. [README](../README.md) ghi phạm vi dữ liệu của bản sao lưu từng đồ thị.

[`SpeedCheck`](../graph-server/src/test/java/vn/graphplatform/performance/SpeedCheck.java) là chương trình đo có `main` riêng. Khi tự đo, cố định dữ liệu, số luồng, JDK và dung lượng heap. Ghi cả thông lượng, độ trễ p95, p99, lượng cấp phát và thời gian GC. Học thêm Java Flight Recorder và JDK Mission Control để tìm nơi tốn CPU hoặc giữ khóa. Dùng JMH khi cần đo riêng một đoạn mã như `Links.of`. Phân biệt số đo của một hàm với thời gian từ khi gửi HTTP tới khi nhận đủ dữ liệu.

### 29.6. Đọc số liệu thay vì chỉ xem màu xanh

Giả sử bộ đếm request tăng từ 100 lên 160 sau 10 giây, tổng thời gian xử lý tăng từ 8 lên 11 giây, lỗi tăng từ 2 lên 5. Trong khoảng đó có 60 yêu cầu, thông lượng 6 yêu cầu/giây, độ trễ trung bình 3/60 = 50 ms và tỷ lệ lỗi 3/60 = 5%. Từ ba bộ đếm này không suy ra p95. Nếu tiến trình khởi động lại làm bộ đếm giảm, cần tách cửa sổ đo. Nếu không có yêu cầu, tránh chia cho 0.

**Khung đo một lần tối ưu.** Ghi phiên bản mã, JDK, RAM tối đa, loại ổ, V, E, phân bố bậc, số luồng, độ nóng cache. Chạy làm nóng, đo lặp, đối chiếu cùng checksum kết quả. Báo riêng khoảng chờ, đọc kho, CPU, ghi và tuần tự hóa. Không biến một lần chạy từ IDE trên năm đỉnh thành cam kết năng lực máy chủ.

### 29.7. Thực hành điều tra worker

Trên JVM test của chính mình, dùng JDK đã chọn ở chương 2. Xem [các lệnh chẩn đoán của jcmd](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jcmd.html). Lấy PID JVM test trong `jcmd -l` rồi thay số minh họa. Thu hai hoặc ba ảnh cách nhau vài giây lúc phát sinh hiện tượng. Giữ file ở nơi riêng vì có thể chứa đường dẫn và thông tin nội bộ.

```powershell
jcmd -l
$testProcessId = 12345
jcmd $testProcessId Thread.print -l
jcmd $testProcessId GC.heap_info
```

Tìm tên worker, khung stack trên cùng, ai đang giữ hay chờ khóa, có đổi vị trí giữa các lần lấy hay không. Với lỗi ở trên, viết test hồi quy theo thứ tự submit → thấy việc bắt đầu → yêu cầu hủy → quan sát trạng thái lịch sử → chờ có hạn đến khi worker rời danh sách → đóng context. Dùng một tín hiệu bắt đầu rõ ràng giúp loại trường hợp hủy trước khi việc kịp chạy. **Phạm vi tài liệu là hướng dẫn điều tra.** Chưa có bản vá cho hiện tượng này.

[↑ Mục lục](#muc-luc) · [Ôn bài 29](#kiem-thu) · [Chương 30 →](#sau-30)

---

<a id="sau-30"></a>

## Chương 30 · Hệ sinh thái Java và Spring nên học tiếp theo nhu cầu

[← Bài 30 từng bước](#he-sinh-thai) · [Mục lục chuyên sâu](#thu-vien)

### 30.1. Chọn công nghệ bằng câu hỏi của dự án

Hãy xem các mục tiếp theo như bài mở rộng trên ứng dụng học tập riêng. Mỗi mục có một đầu vào và một phép đo để so với cơ chế hiện có. Có một jar trên classpath chỉ chứng minh Maven đã giải quyết dependency. Muốn nói tính năng đã dùng, cần tìm nơi cấu hình, nơi gọi và ca kiểm tra tương ứng.

### 30.2. Những phần hệ sinh thái Java nên học bổ sung

| Nên học thêm | Dự án hiện đã cho nền tảng nào | Bài luyện độc lập |
|---|---|---|
| JPA, Hibernate, Spring Data JPA | Spring Data JDBC và SQL tường minh | Ánh xạ quan hệ nguồn và công việc trong một dự án nhỏ, xem SQL phát sinh, học persistence context, lazy loading và N+1. |
| PostgreSQL chuyên sâu, Testcontainers | Flyway, JDBC, khóa hàng và test H2 | Chạy migration trên PostgreSQL dùng riêng cho test, phân tích kế hoạch truy vấn và kiểm tra hai transaction cạnh tranh. |
| OAuth2, OIDC, JWT | Có OIDC tùy chọn bên cạnh phiên và token nội bộ | Làm bài thử với nhà cung cấp danh tính, phân biệt phiên đăng nhập, access token và quyền trên dữ liệu. |
| Spring Batch, Spring Kafka | Importer tự lưu checkpoint, Kafka Clients trực tiếp | Viết một job nhập theo chunk và một consumer có xử lý lỗi, đối chiếu nơi lưu tiến độ và cách chạy lại. |
| WebFlux và Reactor | Spring MVC, SSE và luồng dữ liệu AI | So sánh luồng chặn với luồng reactive, quan sát hủy và tốc độ bên nhận. `Models.read` đang chuyển stream AI sang Java Stream. |
| Redis, cache dùng chung | Cache trong tiến trình, phiên bản schema | Xây ví dụ hai tiến trình cùng đọc metadata và đo độ trễ cập nhật khi cache hết hạn. |
| CI/CD, Docker, OpenTelemetry | Maven, test tự động, Actuator, Prometheus | Tạo pipeline chạy test, đóng gói, khởi động môi trường tạm và quan sát một trace qua HTTP, SQL và tác vụ. |
| Hệ phân tán | Ranh giới module, task bền vững và phục hồi cục bộ | Phân tích điều gì xảy ra nếu hai tiến trình cùng khởi động và cùng gọi `TaskRepository.requeue`. Đọc [mục 18.6](#nhat-ky-chung) rồi phân tích máy nào sở hữu tác vụ, cách giới hạn thời gian giữ quyền và cách xử lý yêu cầu lặp. |

### 30.3. JDBC, ORM và Spring Data JPA

Dùng cùng bài toán một nguồn dữ liệu có nhiều việc nhập. Với JDBC thuần, bạn mở Connection, bind tham số, duyệt ResultSet và ánh xạ từng dòng. JdbcTemplate gom phần quản lý tài nguyên. Spring Data JDBC thêm abstraction repository và cách lưu aggregate. Phần lớn câu hỏi về số lần đọc, phép join và khóa hàng vẫn phải trả lời bằng SQL.

Trong bài riêng dùng Jakarta Persistence, entity có danh tính và trạng thái liên quan đến persistence context. Hibernate là một implementation phổ biến. Spring Data JPA tạo repository dựa trên JPA. Hãy thử bốn trạng thái sau với cùng một bản ghi.

| Lúc quan sát | Điều cần kiểm tra |
|---|---|
| Tạo object mới | Chưa managed. Xem repository xác định mới hay đã có bằng tiêu chí nào. |
| Đưa vào context hoặc tìm bằng ID | So hai lần tìm cùng identity trong một context. Quan sát SQL. |
| Đổi trường khi còn managed, rồi flush | Xem dirty checking tạo UPDATE lúc nào. Flush đồng bộ câu lệnh, transaction vẫn có thể rollback. |
| Đóng context, sửa object đã detached | Kiểm tra dữ liệu có đổi không. Khi merge, dùng đối tượng được trả về để theo dõi bản managed. |

Đọc [quy tắc persist và merge của Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html). Tự tạo 20 nguồn, mỗi nguồn có ba việc. Đo số SELECT khi lần lượt truy cập quan hệ lazy và khi dùng truy vấn tổng hợp trả số đếm. Với yêu cầu chỉ đếm, tải toàn bộ object con gây thêm chi phí. Đây là phiên bản ORM của bài chương 13.

### 30.4. Giao dịch, sự kiện và giao tiếp giữa tiến trình

Xem [quy tắc propagation của Spring Framework](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html). `REQUIRED` thường tham gia giao dịch hiện tại nếu có. `REQUIRES_NEW` cần giao dịch vật lý độc lập, có thể lấy thêm connection trong khi giao dịch ngoài vẫn giữ tài nguyên. `NESTED` phụ thuộc hỗ trợ savepoint của transaction manager. Trên một bài thử SQL, ghi A ở bên ngoài, B ở bean bên trong, chủ động làm B lỗi rồi quan sát khi ngoài bắt hoặc để lỗi truyền ra. Ghi riêng B có commit được không và A có bị đánh dấu rollback-only không. Đi qua bean khác để proxy thực sự nhận lời gọi.

Khi cần phát sự kiện ra Kafka sau thay đổi SQL, thử viết một hàng outbox cùng giao dịch với dữ liệu nghiệp vụ, worker đọc và phát đi. Nếu worker chết sau khi phát nhưng trước đánh dấu xong, phía nhận có thể thấy lại cùng event ID. Thêm khóa chống lặp và kiểm tra tác dụng phụ sau hai lần nhận. Đặt cạnh chương 18 và 27 để nhận ra mỗi thiết kế chọn một nơi lưu quyết định khác nhau.

### 30.5. Servlet MVC, virtual thread và Reactive

Lấy ví dụ gửi nhiều đoạn văn bản tới trình duyệt. MVC với SseEmitter có điểm bắt đầu ở controller và các lệnh gửi sự kiện. Virtual thread giúp tổ chức nhiều thao tác đợi theo cách viết tuần tự, còn database connection và dung lượng hàng đợi vẫn hữu hạn. Trong [Spring WebFlux](https://docs.spring.io/spring-framework/reference/web/webflux.html), bài học mới là Publisher, Subscriber, nhu cầu nhận, hủy subscription và luồng thực thi. `Mono<T>` biểu diễn tối đa một kết quả, `Flux<T>` có thể phát nhiều.

**Thí nghiệm.** Giả lập người nhận chậm, bị ngắt sau năm sự kiện. Đo dữ liệu còn giữ, thời điểm hủy việc gọi mô hình và lúc tài nguyên JDBC được trả. Nếu gọi hàm JDBC chặn ngay trên event loop, các yêu cầu dùng chung luồng đó có thể phải chờ. Đừng chọn WebFlux chỉ vì endpoint có SSE. Cần xét cả thư viện JDBC, JNI và điều kiện hủy ở những tầng dưới.

### 30.6. Kết nối dịch vụ, cache, triển khai

- **HTTP client.** Phân biệt thời gian thiết lập kết nối, thời gian chờ dữ liệu và hạn tổng. Khi server đã ghi nhưng response bị mất, tự gửi lại thao tác tạo có thể sinh bản trùng. Dùng mã yêu cầu bền và phép thử gửi lặp trước khi thêm retry.
- **Redis.** Thiết kế khóa cache có graph ID, phiên bản schema và phạm vi quyền nếu kết quả phụ thuộc người xem. Thử luồng đọc chậm ghi lại cache cũ ngay sau khi luồng sửa đã vô hiệu hóa. Phiên bản ở khóa giúp truy vấn mới tránh dùng giá trị cũ. Định nghĩa hành vi khi Redis mất kết nối.
- **OAuth2 và OIDC.** Tách câu hỏi người dùng là ai, ứng dụng có quyền làm gì và API kiểm tra quyền với graph nào. JWT là một kiểu biểu diễn token. So ba câu hỏi này với session và API token ở chương 11. Bài tập là vẽ sơ đồ đăng nhập và xác định nơi ánh xạ principal vào quyền nghiệp vụ.
- **Testcontainers và PostgreSQL.** Tạo cơ sở dữ liệu thử rỗng, áp migration theo Flyway, chạy test khóa với hai connection, so với H2. Ghi lại khác biệt về kiểu, cách sắp xếp và kế hoạch truy vấn. Dùng tài nguyên tạm do test quản lý.
- **Docker và CI.** Chuỗi kiểm tra nên có biên dịch JDK 25, unit test, test tích hợp, kiểm tra module, đóng gói, thử khởi động và dừng. Đưa thư mục RocksDB ra volume bền. Kiểm tra native library phù hợp hệ điều hành và kiến trúc máy chạy. Khởi động hai app không mặc nhiên cho phép hai tiến trình ghi cùng thư mục kho.
- **Quan sát hệ thống.** Log trả lời việc nào xảy ra. Metric cho thấy tần suất và phân bố. Trace kết nối các đoạn của một request. Với công việc chạy nền, liên hệ request nhận việc, task ID và lịch sử thực thi, tránh đưa mỗi ID riêng lẻ thành nhãn metric tạo quá nhiều chuỗi số liệu.

**Chọn hướng đào sâu.** Backend nghiệp vụ nên ưu tiên SQL trên PostgreSQL, transaction, integration test và quyền. Kỹ sư dữ liệu nên thêm checkpoint, định dạng, partition và hệ quả của phát lại. Kỹ sư nền tảng nên đi sâu JNI, vòng đời, hiệu năng và phục hồi. Người làm tìm kiếm nên bắt đầu bằng tập truy vấn có đáp án chuẩn, chất lượng truy xuất và phạm vi quyền của dữ liệu.

[↑ Mục lục](#muc-luc) · [Ôn bài 30](#he-sinh-thai) · [Chương 31 →](#sau-31)

---

<a id="sau-31"></a>

## Chương 31 · Lộ trình 16 tuần, đồ án, câu hỏi tự kiểm và bảng thuật ngữ

[← Bài 31 từng bước](#lo-trinh) · [Mục lục chuyên sâu](#thu-vien)

Mốc thời gian chỉ là gợi ý để chia bài. Nếu đang học Java lần đầu, đi qua từng tuần và dành thêm thời gian khi chưa tự viết lại được phần thực hành. Mỗi tuần nên có một buổi đọc và tính tay, một buổi debug, một buổi tự làm lại rồi ghi kết quả. Chỉ chuyển chủ đề khi giải thích được đầu vào, kết quả, chi phí và một trường hợp lỗi.

<a id="ke-hoach-hoc"></a>

### 31.1. Lộ trình đầy đủ

| Tuần | Chương | Việc tự làm | Dấu hiệu đã hiểu |
|---:|---|---|---|
| 1 | [1–2](#danh-gia) | Chọn JDK, chạy test đầu tiên, xem bytecode | Phân biệt JDK của terminal, Maven và IDE. Vẽ lại được 14 module thành bốn nhóm. |
| 2 | [3–4](#java) | Tự viết BuoiDau, mô hình cạnh, đỉnh | Có Em dù không có cạnh. Giải thích record, constructor, equals và tính bất biến nông. |
| 3 | [5](#collections) | Đếm bậc bằng vòng lặp rồi Stream | Cả hai cho tổng 4. Biết khi nào dùng List, Set, Map và khi nào phải close. |
| 4 | [6](#dong-thoi) | Điều phối hai luồng và tái hiện mất cập nhật | Giải thích vì sao chỉ thêm volatile cho bộ đếm chưa đủ. |
| 5 | [7–8](#spring) | Gõ WiringTest, đổi scope và đọc báo cáo điều kiện | Xác định ai tạo bean, vì sao inject được cả danh sách và khi nào cần proxy. |
| 6 | [9–11](#mvc) | Theo HTTP tới SQL và quyền | Giải thích một ca thành công, một ca dữ liệu sai và một ca thiếu quyền. |
| 7 | [12–13](#buoi-dau) | Debug wholeWay và importsAFile | Vẽ đường đi qua năm file ingest, tách SQL nội bộ và nguồn ngoài. |
| 8 | [14–16](#schema) | Vẽ 22 dòng nghiệp vụ của đồ thị mẫu khi chưa thêm chỉ mục thuộc tính, TTL hay dữ liệu phụ khác. Chạy ByteLabTest. | Giải mã được khóa và mô tả khi nào dùng OUT, IN. |
| 9 | [17–18](#chi-muc) | Thử đổi tuổi, tranh chấp UNIQUE và phục hồi | Đoán được khoảng quét và quyết định commit dựa vào dấu cha. |
| 10 | [19–20](#thuc-hanh) | Gõ HanhTrinhTest, đổi một cạnh rồi sửa dự đoán | So được byte, rollback và kết quả hai ngôn ngữ. |
| 11 | [21–22](#tac-vu) | Theo task, dựng CSR bằng giấy | Dự trù bộ nhớ, phân biệt xong task với hội tụ và hủy worker. |
| 12 | [23](#duong-di) | Gõ TimDuong từ trí nhớ, thêm giá cạnh | Giải thích tại sao thời điểm đánh dấu của BFS khác lúc chốt trong Dijkstra. |
| 13 | [24–26](#pagerank) | Tính hai vòng PageRank, một lượt Tarjan và tam giác | Tự viết đối chứng chậm, giải thích hướng cạnh và xử lý trùng. |
| 14 | [27–28](#tich-hop) | Vẽ checkpoint hai partition, chấm RRF bốn đoạn | Nêu được dữ liệu nào đã bền và khi nào tìm từ vẫn hoạt động. |
| 15 | [29–30](#kiem-thu) | Chọn một bài điều tra và một bài mở rộng hệ sinh thái | Có bằng chứng trước và sau, chỉ ra được phần chưa kiểm chứng. |
| 16 | [Đồ án](#do-an) | Hoàn thành tính năng nhỏ và buổi bảo vệ | Có test, giải thích lựa chọn, đánh giá chi phí và lỗi còn lại. |

### 31.2. Lộ trình rút gọn tám tuần cho người đã biết Java

| Tuần | Trọng tâm | Sản phẩm tự làm để chứng minh đã hiểu |
|---|---|---|
| 1 | Java Core qua [`Datasource`](../graph-server/src/main/java/vn/graphplatform/ingest/datasource/domain/Datasource.java), [`Source`](../graph-server/src/main/java/vn/graphplatform/ingest/connector/Source.java), [`RowReader`](../graph-server/src/main/java/vn/graphplatform/ingest/format/RowReader.java) | Đọc được một nguồn trong bộ nhớ với cấu hình generic. Có test nguồn rỗng, dữ liệu trùng và reader được đóng. |
| 2 | Spring MVC, DI, DTO, Jackson | Viết lại phản hồi danh sách nguồn bằng record, giữ nguyên hợp đồng JSON, giải thích ai tạo từng bean. |
| 3 | Spring Data JDBC, Flyway và SQL | Đếm số truy vấn trước và sau khi gom `countJobs`. Giải thích khóa hàng và unique qua `GraphServiceTest`. |
| 4 | Security, sự kiện và giao dịch | Viết test thiếu quyền và rollback khi sửa nguồn file. Vẽ rõ sự kiện nào chạy sau commit. |
| 5 | RocksDB, index, snapshot | Vẽ mọi khóa sinh ra từ một cạnh và thử sửa giá trị có chỉ mục. Kiểm tra khóa cũ mất, khóa mới có và đọc hai chiều khớp nhau. |
| 6 | Đồng thời và task | Viết test phân biệt trạng thái hủy với worker đã dừng. Đọc một thread dump và xác định ai đang chờ ai. |
| 7 | Thuật toán, hiệu năng và JVM | Thêm thuật toán đếm hàng xóm phân biệt, xử lý cạnh lặp và tự nối. So sánh kết quả 1 và nhiều luồng. |
| 8 | Chọn Kafka hoặc AI | Kafka thì kiểm tra chạy tiếp sau gián đoạn. AI thì kiểm tra đầu ra sai mẫu, stream bị ngắt và trường hợp chỉ còn tìm từ khóa. Trình bày kết quả bằng test và số đo. |

<a id="do-an"></a>

### 31.3. Đồ án cuối khóa

Thử cài một `GlobalAlgorithm.Group` mới. Đây là phần tính cốt lõi để bắt đầu trong package `algorithm.olap`.

```java
static Outcome neighborCounts(Job job) {
    Network network = job.load(null);
    Links links = network.simple();
    long[] counts = new long[network.size()];
    job.each(network.size(), v -> counts[v] = links.degree(v));
    return Outcome.counts(network, counts);
}
```

Đăng ký tên duy nhất qua `algorithms()` tương tự [PageRank](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java#L14), dùng [`Outcome.counts`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmOutcome.java#L31) và đối chiếu với cách chậm dùng `Set` trên đồ thị nhỏ. Với ví dụ A, B, C ở chương 22, kết quả theo thứ tự đỉnh là **[1, 2, 1]**. Thêm một đỉnh D cô lập để kiểm tra 0. Bài này luyện việc xác định đúng nghĩa “hàng xóm”, chọn cấu trúc dữ liệu, khởi tạo trước phần dùng chung và phân công mỗi worker ghi một ô. Đoạn mã là gợi ý thực hành, chưa được tích hợp vào ứng dụng.

**Yêu cầu tự đặt cho bài làm.** Đặt tên riêng chưa được đăng ký, ví dụ `distinct_neighbor_count`. Mỗi đỉnh trả số hàng xóm phân biệt theo cả hai chiều, bỏ self-loop, đỉnh cô lập bằng 0. Với bộ năm người, đáp án theo An, Bình, Chi, Dung, Em là `[3, 2, 2, 1, 0]`. Tổng 8 bằng hai lần số cạnh đơn vô hướng. Nếu thêm Bình → An, tổng này vẫn là 8.

| Mốc | Sản phẩm | Ca cần chứng minh |
|---|---|---|
| A. Đặc tả | Một trang ghi rõ hướng, trùng, vòng, quyền, bộ nhớ | Người khác tính tay được năm kết quả. |
| B. Đối chứng | Java thuần dùng Map chứa Set, loại tự nối | Thử đỉnh cô lập, hai cạnh ngược nhau và nhiều cạnh chung hai đầu. |
| C. Cài đặt | Một bean Group và hàm xử lý trên Network | Khóa duy nhất, không tự mở RocksDB, mỗi worker ghi đúng ô đã chia. |
| D. Tích hợp | Test kiểu [`AlgorithmApiTest`](../graph-server/src/test/java/vn/graphplatform/algorithm/web/AlgorithmApiTest.java#L39) | Submit, đọc trạng thái, phân trang, kiểm tra ít quyền. |
| E. Tin cậy | Test ngẫu nhiên có seed cố định, so 1 và nhiều luồng | So theo ID. Nếu lỗi phải tái hiện được từ seed và danh sách cạnh. |
| F. Đánh giá | Bảng đo tách nạp, tính, lưu, heap và thời gian dừng | Phân biệt chi phí `simple()` lần đầu với lúc cache đã có. |

**Tự chấm 100 điểm.** Luật và kết quả 30, chứng minh bằng test độc lập 25, tích hợp Spring và module 15, tài nguyên và hủy 15, đo lường và giải thích 15. Nếu thuật toán dùng dữ liệu ngoài quyền người chạy, quay lại chương 11 trước khi đánh giá hiệu năng.

<a id="cai-thien"></a>

### 31.4. Năm bài cải thiện có căn cứ từ repo

| Thứ tự gợi ý | Bài toán | Tiêu chí hoàn thành |
|---|---|---|
| 1 | Hủy tác vụ Gremlin ở `runLater` | Cả lịch sử và tình trạng worker đều phản ánh việc đã dừng. JVM test tự thoát khi chạy riêng và chạy cả bộ. |
| 2 | Tránh đếm số việc nhập riêng cho từng nguồn | Đo số câu SQL cho trang 1 và 20 nguồn. Phần đếm được gom theo trang, kết quả và quyền giữ nguyên. |
| 3 | Kiểm tra quota khi lọc đồ thị trước OLAP | Test phân biệt số đỉnh trước và sau lọc. Thông báo lỗi nêu được biện pháp có tác dụng hoặc cách cấp phát đã được điều chỉnh có kiểm chứng. |
| 4 | Phát hiện đăng ký trùng tên | So sánh `putAll` trong [`GlobalAlgorithms`](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/GlobalAlgorithms.java) với `Collectors.toMap` trong [`QueryEngines`](../graph-server/src/main/java/vn/graphplatform/query/application/QueryEngines.java). Viết test khi hai nhóm khai báo cùng tên và báo rõ tên bị trùng thay vì ghi đè âm thầm. |
| 5 | Cập nhật tài liệu kiến trúc khi đổi module | Sơ đồ có `compat`, `NOTE` và cách `TaskRunner` dùng executor của JDK. Đối chiếu trực tiếp với `package-info.java` và enum `Table`. |

Đây là đề xuất luyện tập. Phần đánh giá này giữ nguyên mã nghiệp vụ.

<a id="tu-kiem"></a>

### 31.5. Đề tự kiểm cuối khóa

Che bảng đáp án và trả lời thành tiếng. Với mỗi câu, chỉ ra một lớp trong repo làm bằng chứng.

| Câu | Tình huống |
|---:|---|
| 1 | Tại sao Map dùng byte[] làm khóa có thể không tìm ra dãy vừa giải mã? |
| 2 | Làm sao một record vẫn có thể để lộ dữ liệu thay đổi được? |
| 3 | Trong WiringTest, tạo Dem thủ công và lấy Dem từ context khác nhau ở đâu? |
| 4 | Tại sao một service gọi phương thức khác của chính nó có thể không tạo transaction mới? |
| 5 | Khi một request tạo đồ thị thất bại, những tài nguyên nào cần kiểm tra ngoài hàng SQL? |
| 6 | Tại sao không dùng trực tiếp chỉ mục CREATING để trả toàn bộ kết quả? |
| 7 | Tìm tuổi ≤ 30 thì nên dừng tại P(30) hay sau nhóm P(30)? |
| 8 | Con đã prepare, cha chưa có dấu, mở lại kho phải làm gì? |
| 9 | Một đường có ba cạnh, vì sao có thể có sáu dòng lưu kề? |
| 10 | Khi nào tổng bậc của năm người là 4, khi nào là 8? |
| 11 | Đang chờ B giá 10 thì thấy B giá 5. Cần tìm bản cũ trong heap để xóa không? |
| 12 | Em đứng riêng. Tại sao xóa Em lại làm điểm PageRank của người khác đổi? |
| 13 | Thay Dung → An bằng An → Dung, số WCC và SCC thế nào? |
| 14 | Kafka chưa nhận commit, kho đã ghi mốc 43. Đọc lại từ đâu trong ví dụ? |
| 15 | Hai nhánh tìm kiếm có thang điểm khác nhau. Vì sao RRF dùng thứ hạng? |
| 16 | Vì sao BUILD SUCCESS chưa đủ bằng chứng rằng server dừng sạch? |

### 31.6. Đáp án và chỗ đọc lại

| Câu | Lập luận ngắn |
|---:|---|
| 1 | Mảng dùng danh tính cho equals mặc định. Dùng biểu diễn khóa có so nội dung ổn định hoặc comparator thích hợp. [Chương 4](#oop). |
| 2 | Thành phần final có thể trỏ tới List mutable. Xem bản sao phòng vệ và độ sâu của các phần tử. [Chương 4](#oop). |
| 3 | Cùng logic đếm, khác bên chịu trách nhiệm tạo và quản lý phụ thuộc, scope và khả năng xử lý qua container. [Chương 7](#spring). |
| 4 | Lời gọi nội bộ không đi qua proxy mới ở mô hình proxy mặc định. Kiểm tra giao dịch ngoài đã có hay chưa. [Chương 10](#jdbc). |
| 5 | Thư mục và handle RocksDB, cache, sự kiện đã phát, công việc dọn. Theo pha thực thi của listener. [Chương 12](#buoi-dau). |
| 6 | Chưa lập đủ chỉ mục cho dữ liệu cũ, có thể bỏ sót kết quả. [Chương 17](#chi-muc). |
| 7 | Cận trên loại trừ là after(P(30)), vì còn nhiều ID khác nhau có cùng tuổi. [Chương 17](#chi-muc). |
| 8 | Rollback phần còn prepared khi mở lại không thấy dấu. [Chương 18](#giao-dich-kho). |
| 9 | Mỗi cạnh có OUT và IN để quét từ một trong hai đầu. [Chương 16](#byte). |
| 10 | Tổng bậc ra hoặc tổng bậc vào bằng 4. Cộng cả hai bằng 8. Đồ thị đơn vô hướng mẫu cũng có tổng bậc 8. [Chương 22](#da-luong). |
| 11 | Không cần. Hàng đợi có thể giữ cả hai, done loại bản muộn. [Chương 23](#duong-di). |
| 12 | Thay đổi cả phân phối khởi đầu lẫn điểm từ đỉnh không có cạnh ra. [Chương 24](#pagerank). |
| 13 | Vẫn 2 WCC và 3 SCC. Chiều tiếp cận Dung đổi nhưng không tạo đường khứ hồi. [Chương 25](#cong-dong). |
| 14 | Từ 43 của partition đó khi mốc công việc còn hợp lệ. [Chương 27](#tich-hop). |
| 15 | Bảo toàn tín hiệu xếp hạng của mỗi nguồn mà không cần điểm gốc cùng đơn vị. [Chương 28](#ai). |
| 16 | Worker có thể vẫn giữ tài nguyên sau khi assertion hoàn tất. Xem thread dump và thời gian dừng. [Chương 29](#kiem-thu). |

<a id="thuat-ngu"></a>

### 31.7. Bảng thuật ngữ tra nhanh

| Thuật ngữ | Cách hiểu trong dự án |
|---|---|
| Class, instance, reference | Bản mô tả kiểu, đối tượng thực khi chạy và giá trị dùng để tham chiếu đối tượng đó. |
| Classpath, dependency, starter | Nơi tìm lớp và tài nguyên, thành phần cần cho build hoặc runtime, gói tập hợp phụ thuộc theo chức năng. |
| IoC, DI, bean | Bên ngoài điều phối, đưa phụ thuộc vào đối tượng và đối tượng do container quản lý. |
| Proxy, interceptor | Đối tượng đứng giữa lời gọi và đích, thành phần chạy logic quanh một điểm xử lý. |
| DTO, entity, aggregate | Dữ liệu truyền qua biên, đối tượng có danh tính, nhóm dữ liệu được quản lý theo một gốc nghiệp vụ. |
| JDBC, driver, pool | API Java kết nối SQL, lớp thực hiện giao tiếp với hệ quản trị, tập connection tái sử dụng. |
| Migration, schema | Thay đổi cấu trúc theo phiên bản và mô tả dữ liệu hợp lệ. Phân biệt SQL với schema từng đồ thị. |
| Transaction, savepoint, snapshot | Đơn vị commit, mốc quay lui trong lần ghi, góc nhìn dữ liệu tại một thời điểm. |
| JNI, WAL, SST | Ranh giới Java và native, nhật ký ghi trước, file bảng đã sắp khóa. |
| Prefix, range, cursor | Phần đầu của khóa, khoảng khóa, vị trí duyệt có vòng đời. |
| AST, plan, engine | Cây biểu diễn cú pháp, kế hoạch tìm, bộ máy thực thi. |
| OLTP, OLAP, CSR | Trong nhóm thuật toán là truy vấn cục bộ, tính phân tích nền, cấu trúc mảng kề nén. |
| Checkpoint | Ở ingest là mốc tiếp tục. Với RocksDB có thể chỉ bộ file chụp trạng thái để mở lại. |
| RAG, embedding, RRF | Truy xuất dữ liệu hỗ trợ câu trả lời, biểu diễn vector và kết hợp theo hạng. |
| SSE, MCP | Đẩy sự kiện qua HTTP và giao thức để trợ lý giao tiếp với công cụ, tài nguyên. |
| Latency, throughput, p95 | Độ trễ, lượng xử lý mỗi đơn vị thời gian, mốc mà khoảng 95% quan sát không vượt quá. |

**Tự kiểm tra sau mỗi tuần.** Chọn một tính năng, giải thích bằng lời của mình, viết lại phần nhỏ nhất khi đóng file gốc, dự đoán một lỗi và viết test tái hiện. Khi có thể giải thích vì sao một phương án đúng, giới hạn của nó nằm ở đâu và đo được tác động sau khi thay đổi, bạn đã chuyển từ đọc code sang làm chủ phần đó.

[↑ Mục lục](#muc-luc) · [Ôn bài 31](#lo-trinh)

# Trang 14. Công cụ làm việc

Biết Java mà chưa biết dùng công cụ thì giống biết nấu ăn mà chưa vào bếp bao giờ. Trang này gồm những thứ người đi làm dùng **mỗi ngày**, nhưng sách lập trình hiếm khi dạy: cửa sổ lệnh, Git, đọc vết lỗi, gỡ lỗi từng bước, nhìn vào một chương trình đang chạy.

Không cần đọc một mạch. Mỗi mục đứng riêng được, gặp việc gì thì mở mục đó.

| Bạn đang gặp | Mở mục |
|---|---|
| Chưa quen gõ lệnh | [1](#1-cửa-sổ-lệnh) |
| Muốn sửa thử mà sợ hỏng | [2](#2-git-cỗ-máy-thời-gian) |
| Màn hình đỏ chữ `Exception` | [4](#4-đọc-vết-lỗi) |
| Kết quả sai mà không báo lỗi | [5](#5-gỡ-lỗi-từng-bước) |
| Nút bấm không ăn | [6](#6-nhìn-yêu-cầu-đi-qua-trình-duyệt) |
| Chương trình chậm, treo, đầy bộ nhớ | [8](#8-khám-một-chương-trình-java-đang-chạy) |
| Máy đồng nghiệp chạy được, máy mình thì không | [9](#9-chạy-được-trên-máy-tôi) |

## 1. Cửa sổ lệnh

Trong Windows, mở **PowerShell** (hoặc trong VS Code nhấn `` Ctrl+` ``). Mỗi dòng lệnh gồm tên chương trình, rồi các lời dặn:

```powershell
mvn test "-Dtest=BytesTest"
```

`mvn` là chương trình, `test` là việc cần làm, `-Dtest=BytesTest` là lời dặn thêm.

| Muốn | Gõ |
|---|---|
| Đang ở thư mục nào | `pwd` |
| Có những gì ở đây | `ls` |
| Đi vào thư mục, đi ra | `cd graph-server`, `cd ..` |
| Xem một file | `Get-Content README.md -TotalCount 20` |
| Tìm chữ trong mọi file | `Get-ChildItem -Recurse -Filter *.java \| Select-String "checkPassword"` |
| Dừng chương trình đang chạy | `Ctrl+C` |
| Gọi lại lệnh cũ | Phím mũi tên lên |

**Biến môi trường** là những mẩu cài đặt nằm ngoài chương trình. Đặt trong PowerShell thì chỉ có tác dụng ở **đúng cửa sổ đó**, đóng là hết:

```powershell
$env:GRAPH_PORT = "8090"
```

Đây là chỗ hay làm người mới bối rối: đặt biến ở cửa sổ này rồi chạy chương trình ở cửa sổ khác. `PATH` là biến đặc biệt nhất, nó liệt kê những thư mục mà Windows tìm chương trình. Gõ `java` mà báo *không nhận ra lệnh* nghĩa là thư mục chứa `java.exe` chưa có trong `PATH`.

> **Hay nhầm.** Máy có thể cài nhiều bản Java. `java -version` và `mvn -v` có thể trả lời **hai bản khác nhau**, vì Maven nghe theo biến `JAVA_HOME`. Dự án này cần dòng *Java version* của `mvn -v` là 25.

**Cổng** (*port*) là số phòng trong một tòa nhà. Địa chỉ `127.0.0.1` là máy của chính bạn, `:8090` là phòng số 8090. Hai chương trình không ở chung một phòng, nên mới có lỗi `Port 8090 was already in use`. Xem ai đang ở đó:

```powershell
Get-NetTCPConnection -LocalPort 8090 -State Listen | Select-Object OwningProcess
Get-Process -Id <số vừa hiện ra>
```

Nhìn tên cho rõ rồi mới tắt. Không biết nó là gì thì đổi cổng của mình, đừng tắt của người khác.

## 2. Git: cỗ máy thời gian

Git chụp lại toàn bộ thư mục mỗi khi bạn bảo nó chụp, và cho quay về bất kỳ tấm nào. Dùng một mình cũng đáng.

| Từ | Nghĩa |
|---|---|
| **Repository** | Thư mục được Git theo dõi |
| **Commit** | Một tấm ảnh chụp, kèm lời ghi |
| **Staging** | Khay đựng những thay đổi sẽ có trong tấm ảnh tới |
| **Branch** | Một nhánh thời gian riêng, thử gì ở đó không ảnh hưởng nhánh chính |
| **Merge** | Nhập một nhánh vào nhánh khác |
| **Remote** | Bản ở máy khác, ví dụ trên GitHub |
| **Pull request** | Lời xin nhập nhánh, để người khác đọc trước |

Bắt đầu với dự án này:

```powershell
git init                                   # bắt đầu theo dõi thư mục
git add .                                  # cho mọi thay đổi vào khay
git commit -m "Bản đầu"                    # chụp

git switch -c thu-ham-moi                  # mở một nhánh để thử
# … sửa mã …
git status                                 # những file nào đã đổi
git diff                                   # đổi từng dòng ra sao
git add graph-server/src
git commit -m "Thêm hàm dao_chu cho Cypher"

git switch -                               # quay về nhánh cũ
git merge thu-ham-moi                      # nhập vào
```

Ba câu cứu mạng:

| Tình huống | Lệnh |
|---|---|
| Sửa hỏng một file, muốn lấy lại bản đã chụp | `git restore đường/dẫn/file` (**mất phần chưa chụp**) |
| Cất tạm việc dở để làm việc khác | `git stash`, xong thì `git stash pop` |
| Dòng này ai viết, vì sao | `git blame file`, rồi `git show <mã>` |

**Cái gì không đưa vào Git?** File sinh ra được (`target/`, `node_modules/`), dữ liệu (`data/`), và **mọi bí mật**. Danh sách nằm ở `.gitignore`. Lỡ đưa mật khẩu lên thì xóa ở lần chụp sau là không đủ, vì ảnh cũ vẫn còn. Phải **đổi mật khẩu đó**.

**Lời ghi tốt** nói *vì sao*, không kể lại *cái gì*. "Sửa lỗi" là vô ích. "Đếm sai khi hai người cùng xóa một đỉnh" thì sáu tháng sau vẫn dùng được.

## 3. Trình soạn mã

Dự án dùng được với VS Code hay IntelliJ. Với VS Code, cài **Extension Pack for Java** và **Spring Boot Extension Pack**. Học mấy phím này trước, chúng thay cho việc cuộn chuột cả ngày:

| Phím (VS Code) | Việc |
|---|---|
| `Ctrl+P` | Mở file theo tên. Gõ `GrServ` ra `GraphService` |
| `F12` | Nhảy tới nơi khai báo |
| `Shift+F12` | Ai đang gọi hàm này |
| `Ctrl+F12` | Nhảy tới lớp thực hiện một interface |
| `Alt+←` | Quay lại chỗ vừa đứng |
| `F2` | Đổi tên ở mọi nơi cùng lúc |
| `Ctrl+Shift+F` | Tìm trong cả dự án |
| `Ctrl+.` | Gợi ý cách sửa lỗi |

`Shift+F12` và `Ctrl+F12` là hai phím quan trọng nhất khi đọc dự án lạ. Tài liệu từng dòng ở đây có sẵn mục *Ai gọi* và *Làm theo lời hứa của*, cùng một thông tin.

## 4. Đọc vết lỗi

Chữ đỏ dài hai màn hình trông đáng sợ, nhưng nó là **món quà**: chương trình nói đúng chỗ nó hỏng. Gõ và chạy:

```java
// Tự gõ: VetLoi.java
import java.util.Map;

public class VetLoi {
    static final Map<String, Integer> TUOI = Map.of("An", 25, "Bình", 30);

    static int tuoi(String ten) {
        return TUOI.get(ten);
    }

    static int tong(String... tenNguoi) {
        int tong = 0;
        for (String ten : tenNguoi) tong += tuoi(ten);
        return tong;
    }

    public static void main(String[] args) {
        System.out.println(tong("An", "Bình"));
        try {
            System.out.println(tong("An", "Chi"));
        } catch (NullPointerException e) {
            throw new IllegalStateException("Không cộng được tuổi", e);
        }
    }
}
```

Phần quan trọng của những gì hiện ra:

```text
55
Exception in thread "main" java.lang.IllegalStateException: Không cộng được tuổi
	at VetLoi.main(VetLoi.java:22)
Caused by: java.lang.NullPointerException: Cannot invoke "java.lang.Integer.intValue()"
           because the return value of "java.util.Map.get(Object)" is null
	at VetLoi.tuoi(VetLoi.java:8)
	at VetLoi.tong(VetLoi.java:13)
	at VetLoi.main(VetLoi.java:20)
	at java.base/jdk.internal.reflect…
```

Đọc theo bốn bước:

1. **Tìm `Caused by` cuối cùng.** Đó là nguyên nhân gốc. Những dòng phía trên chỉ là lớp giấy gói.
2. **Đọc câu của nó.** Từ Java 14 câu này rất rõ: `Map.get` trả về null, mà ta lại đòi lấy số từ null.
3. **Tìm dòng `at` đầu tiên thuộc mã của mình.** Ở đây là `VetLoi.java:8`. Trong dự án thì tìm `vn.graphplatform`. Những dòng `java.base`, `org.springframework` thường là người chuyển thư, không phải thủ phạm.
4. **Đọc xuống để biết đường tới đó**: `main` gọi `tong`, `tong` gọi `tuoi`.

Vì sao `TUOI.get("Chi")` trả về null mà không báo lỗi? Vì không có Chi trong bảng. Mã đúng phải nói rõ muốn gì khi không có, xem [Trang 1, Optional](01-java-co-ban.md#11-optional-nói-rõ-có-thể-không-có).

### Những lỗi hay gặp trong dự án này

| Thấy | Thường là |
|---|---|
| `NullPointerException` | Quên xét trường hợp không có |
| `NoSuchBeanDefinitionException`, `No qualifying bean` | Thiếu `@Component`, `@Service`, hoặc cài đặt đang tắt lớp đó |
| `BeanCurrentlyInCreationException` | Hai lớp cần nhau thành vòng |
| `DataIntegrityViolationException` | Phạm ràng buộc trong SQL: trùng tên, thiếu cột bắt buộc |
| `BadSqlGrammarException` | Sai câu SQL, đọc `Caused by` để thấy vị trí |
| `ConcurrentModificationException` | Vừa duyệt danh sách vừa sửa nó |
| `StackOverflowError` | Hàm gọi chính nó không dừng |
| `OutOfMemoryError` | Giữ quá nhiều thứ. Xem mục 8 |
| `ClassCastException` | Tưởng là kiểu này, thật ra là kiểu khác |

**Khi hỏi người khác hoặc tìm trên mạng**, chép câu của `Caused by` cuối cùng, bỏ tên riêng và dữ liệu của bạn đi.

## 5. Gỡ lỗi từng bước

Chương trình chạy xong, không báo gì, mà kết quả sai. Lúc này cần **debugger**: nó cho dừng chương trình ở một dòng, xem mọi biến, rồi đi từng bước.

1. Mở một bài kiểm thử, ví dụ `BytesTest`.
2. Bấm vào lề trái, cạnh số dòng. Hiện một **chấm đỏ** (*breakpoint*).
3. Bấm phải vào nút chạy cạnh tên bài, chọn **Debug Test**.
4. Chương trình dừng ở chấm đỏ. Nhìn bảng **Variables** bên trái.

| Phím (VS Code) | Việc |
|---|---|
| `F10` | Chạy hết dòng này, sang dòng sau |
| `F11` | Đi **vào trong** hàm được gọi |
| `Shift+F11` | Chạy nốt hàm này rồi đi ra |
| `F5` | Chạy tiếp tới chấm đỏ kế |

Mẹo cho vòng lặp một triệu lần: bấm phải vào chấm đỏ, chọn **Edit Breakpoint**, gõ điều kiện như `name.equals("Chi")`. Nó chỉ dừng khi điều kiện đúng.

**Gỡ lỗi máy chủ đang chạy.** Khởi động nó với một cửa cho debugger:

```powershell
mvn spring-boot:run "-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005"
```

Rồi trong VS Code tạo cấu hình **Attach** tới cổng 5005. Đặt chấm đỏ trong [`GraphController`](../ma-nguon/catalog/dich-vu.md#graphcontrollerjava), bấm nút trên trình duyệt, chương trình dừng đúng chỗ.

> **Chỉ mở cửa này trên máy mình.** Ai nối được vào cổng debug thì chạy được mã tùy ý trong chương trình. Vì vậy ở trên ghi rõ `127.0.0.1`.

**Cách tìm lỗi không cần công cụ: chia đôi.** Kết quả cuối sai. In ra ở giữa đường. Ở giữa đã sai thì lỗi ở nửa đầu, chưa sai thì ở nửa sau. Lặp lại. Mười lần chia đôi khoanh được một nghìn dòng về một dòng.

**Và cách tốt nhất: viết bài kiểm thử tái hiện lỗi.** Nó chạy lại được bao nhiêu lần cũng được, báo cho bạn biết lúc nào sửa xong, và canh để lỗi không quay lại.

## 6. Nhìn yêu cầu đi qua trình duyệt

Nhấn `F12`, chọn thẻ **Network**, rồi bấm nút trên màn hình. Mỗi dòng là một lá thư gửi tới máy chủ.

| Cột hoặc thẻ | Xem để biết |
|---|---|
| Status | 200 là được. 4xx là gửi sai, 5xx là máy chủ hỏng |
| Name | Địa chỉ API. Mang đi tra ở [Tra tên file và địa chỉ API](../ma-nguon/tra-cuu.md#địa-chỉ-api) là ra hàm Java |
| Payload | Đã gửi đi những gì |
| Response | Máy chủ trả lời gì, có câu `message` tiếng Việt |
| Time | Mất bao lâu, chờ máy chủ hay chờ mạng |

Từ đó biết ngay lỗi ở bên nào:

- **Không có dòng nào hiện ra** khi bấm: lỗi ở giao diện, xem thẻ **Console**.
- **Gửi đi đã sai**: lỗi ở giao diện.
- **Gửi đúng mà trả về sai**: lỗi ở máy chủ.
- **Trả về đúng mà hiện sai**: lại là giao diện.

Bấm phải vào một dòng, chọn **Copy → Copy as cURL** là có câu lệnh gửi lại y hệt từ cửa sổ lệnh. Cẩn thận: trong đó có cookie đăng nhập của bạn, đừng dán cho người khác.

## 7. Nhật ký

`System.out.println` hợp với chương trình tập viết. Chương trình thật dùng **logger**, vì có mức độ, có giờ, có tên lớp, và tắt mở được mà không sửa mã.

| Mức | Dùng cho | Có cần ai thức dậy không |
|---|---|---|
| `ERROR` | Hỏng thật, cần người xem | Có |
| `WARN` | Lạ, nhưng vẫn chạy tiếp được | Sáng mai xem |
| `INFO` | Mốc quan trọng: đã khởi động, đã đổi máy chính | Không |
| `DEBUG` | Chi tiết để tìm lỗi, bình thường tắt | Không |

Bật chi tiết cho đúng một chỗ, không cần dựng lại:

```powershell
java -jar graph-server.jar --logging.level.org.springframework.jdbc.core=debug
```

Dòng trên làm hiện ra từng câu SQL được chạy. Hai luật của dự án: người dùng gõ sai thì **không** ghi `ERROR`, nếu không lỗi thật chìm nghỉm giữa hàng nghìn dòng; và không bao giờ ghi mật khẩu, token hay nội dung dữ liệu.

## 8. Khám một chương trình Java đang chạy

JDK có sẵn dụng cụ khám bệnh. Không cần cài gì, không cần tắt chương trình.

```powershell
jcmd -l                              # những chương trình Java đang chạy, kèm số hiệu
```

### "Nó treo rồi"

Hỏi mọi luồng đang đứng ở dòng nào:

```powershell
jcmd <số hiệu> Thread.dump_to_file luong.txt
```

Mở file, tìm `vn.graphplatform`. Nhiều luồng cùng đứng ở một dòng là chỗ nghẽn. Hai luồng chờ nhau là khóa chéo, [Trang 2](02-java-nang-cao.md#6-khóa-chéo-deadlock) nói cách tránh.

> **Hay nhầm.** Lệnh cũ `Thread.print` **không hiện luồng ảo**. Máy chủ này xử lý mỗi yêu cầu trên một luồng ảo, nên dùng `Thread.print` sẽ tưởng là chẳng ai làm gì.

### "Nó chậm"

Đừng đoán. **Java Flight Recorder** ghi lại chương trình làm gì, tốn rất ít sức nên bật được cả trên máy thật:

```powershell
jcmd <số hiệu> JFR.start duration=60s filename=ghi.jfr
# … dùng phần mềm trong một phút …
jfr view hot-methods ghi.jfr          # hàm nào tốn máy nhất
jfr view gc-pauses ghi.jfr            # dừng để dọn rác bao lâu
```

Muốn xem bằng hình thì mở file đó bằng **JDK Mission Control**. [Trang 11, mục 9](11-kiem-thu-van-hanh.md#9-tối-ưu-đo-trước-sửa-sau) nói cách biến con số thành việc phải sửa.

### "Nó đầy bộ nhớ"

```powershell
jcmd <số hiệu> GC.heap_info           # đang dùng bao nhiêu
jcmd <số hiệu> GC.heap_dump heap.hprof # chép toàn bộ bộ nhớ ra file
```

Mở `heap.hprof` bằng Eclipse MAT, nhìn danh sách những thứ chiếm chỗ nhiều nhất. File này chứa **mọi dữ liệu đang có trong bộ nhớ**, kể cả mật khẩu, nên giữ kín và xóa sau khi xem. Lệnh cũng làm chương trình đứng lại một lúc, đừng chạy vào giờ cao điểm.

Nhớ rằng RocksDB dùng bộ nhớ **ngoài** heap. Windows báo chương trình tốn 2 GB mà heap chỉ có 500 MB thì phần còn lại nằm ở đó.

## 9. "Chạy được trên máy tôi"

Câu nói kinh điển, và ba lớp thuốc cho nó.

**Lớp 1: khóa phiên bản.** `pom.xml` ghi đúng bản của từng thư viện. `pnpm-lock.yaml` cũng vậy cho giao diện. Hai người dựng ở hai nơi ra cùng một thứ.

**Lớp 2: Docker.** Gói cả Java và hệ điều hành tối thiểu vào một cái hộp:

| Từ | Nghĩa |
|---|---|
| **Image** | Khuôn: hệ điều hành, Java, chương trình, đóng thành một khối không đổi |
| **Container** | Một cái hộp đang chạy, đúc từ khuôn. Xóa đi đúc lại lúc nào cũng được |
| **Volume** | Ngăn tủ bên ngoài hộp, để dữ liệu không mất theo hộp |
| **Dockerfile** | Công thức làm khuôn |
| **compose.yaml** | Nhiều hộp chạy cùng nhau |

```powershell
docker compose up -d          # dựng và chạy ở nền
docker compose logs -f server # xem nhật ký
docker compose down           # tắt; thêm -v là XÓA LUÔN dữ liệu
```

**Lớp 3: CI.** Một máy khác, sạch, tự làm lại mọi thứ mỗi lần có người đẩy mã lên. Của dự án nằm ở `.github/workflows/ci.yml`: chạy kiểm thử máy chủ hai lượt, một với H2, một với PostgreSQL, rồi kiểm giao diện.

> **Nói thật.** Lớp 2 và lớp 3 của dự án đã viết xong nhưng **chưa chạy lần nào**, vì máy phát triển không có Docker và mã chưa nằm trên GitHub. Coi như bài tập.

## 10. Theo dõi khi có người dùng thật

Trên máy mình thì nhìn cửa sổ. Trên máy thật thì cần thứ canh giúp:

| Thứ | Việc | Ở dự án này |
|---|---|---|
| **Health check** | Còn sống không? Có nên gửi khách tới không? | `/actuator/health`, trả về `{"status":"UP"}` |
| **Prometheus** | Cứ vài giây hỏi số liệu một lần rồi cất lại | Đọc `/actuator/prometheus`, cần quyền quản trị hệ thống |
| **Grafana** | Vẽ số liệu đó thành biểu đồ, đặt báo động | Nối vào Prometheus |
| **Trang Vận hành** | Bản gọn có sẵn, không cần cài gì thêm | **Quản trị → Vận hành** |

Nên canh bốn con số trước tiên: **thời gian trả lời**, **số yêu cầu**, **tỷ lệ lỗi**, và **mức đầy** của bộ nhớ, ổ đĩa. Bộ bốn này có tên là *four golden signals*, từ sách về vận hành của Google.

Báo động chỉ nên kêu khi **có việc phải làm ngay**. Kêu mỗi ngày mười lần thì một tuần sau không ai nghe nữa.

## 11. Đọc mã của người khác

Công việc thật là đọc mã nhiều hơn viết mã. Cách ít mệt nhất:

1. **Chạy nó trước.** Bấm thử tính năng cho tới khi đoán được nó làm gì.
2. **Tìm cửa vào.** Với web thì là địa chỉ API, từ đó ra controller.
3. **Đi một đường duy nhất** từ cửa vào tới chỗ ghi dữ liệu. Bỏ qua mọi nhánh khác.
4. **Đọc bài kiểm thử của nó.** Đó là ví dụ gọi thật kèm kết quả đúng.
5. **Vẽ ra giấy** năm, sáu lớp đã gặp và mũi tên giữa chúng.
6. **Đổi một chỗ nhỏ rồi xem hỏng gì.** Cách kiểm tra mình hiểu đúng chưa.

Đọc mã dự án này thì bắt đầu ở [Bản đồ mã nguồn](../ma-nguon/ban-do.md), sửa thì theo [Sổ tay bảo trì](../ma-nguon/bao-tri.md).

## 12. Bài tập

1. Chạy `VetLoi.java`. Sửa hàm `tuoi` để khi không có người đó thì ném lỗi có câu rõ ràng, nêu tên người bị thiếu.
2. Đặt chấm đỏ trong `BytesTest`, đi vào hàm ghi số nguyên bằng `F11`, xem từng byte được tạo ra.
3. Mở thẻ Network, bấm **Tìm dữ liệu** rồi gõ một tên. Tìm địa chỉ được gọi, tra ra hàm Java, mở trang giải thích của nó.
4. Tạo một kho Git trong thư mục dự án, mở nhánh `thu`, sửa một câu báo lỗi, xem `git diff`, rồi bỏ thay đổi bằng `git restore`.
5. Ghi 30 giây bằng JFR trong lúc chạy một thuật toán toàn đồ thị. Hàm nào đứng đầu?

**Gợi ý lời giải bài 1:**

```java
static int tuoi(String ten) {
    Integer tuoi = TUOI.get(ten);
    if (tuoi == null) throw new IllegalArgumentException("Chưa có tuổi của " + ten);
    return tuoi;
}
```

Lỗi vẫn là lỗi, nhưng bây giờ người đọc biết ngay thiếu ai, thay vì phải đoán từ một con số null.

## 13. Nhớ lại nhanh

- Biến môi trường chỉ sống trong cửa sổ đặt nó. `mvn -v` cho biết Maven dùng Java nào.
- Vết lỗi: tìm `Caused by` cuối cùng, rồi dòng đầu tiên thuộc mã của mình.
- Sai mà không báo lỗi: chấm đỏ, hoặc chia đôi.
- Thẻ Network nói ngay lỗi ở giao diện hay ở máy chủ.
- Treo thì `Thread.dump_to_file`, chậm thì JFR, đầy thì `heap_dump`. Đo trước, sửa sau.
- Bí mật không vào Git, không vào nhật ký, không vào cổng mở ra ngoài.

Hết mười bốn trang. Quay lại [Bản đồ kiến thức](ban-do-kien-thuc.md) để xem còn mảng nào muốn đào sâu.

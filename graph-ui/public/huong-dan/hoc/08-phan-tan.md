# Trang 8. Nhiều máy chủ: hệ phân tán

Cạnh **An quen Bình** đang nằm trên một máy. Máy đó hỏng ổ đĩa thì sao? Câu trả lời đầu tiên ai cũng nghĩ ra: để thêm hai máy nữa giữ cùng dữ liệu. Câu trả lời đó đúng, và mở ra một loạt câu hỏi khó:

- Ghi vào máy nào? Hai người cùng lúc ghi vào hai máy khác nhau thì theo ai?
- Máy chính im lặng. Nó chết rồi, hay chỉ là đứt dây mạng?
- Máy chính cũ sống lại và **vẫn tưởng mình là máy chính** thì sao?
- Gửi lệnh ghi đi, không thấy trả lời. Đã ghi hay chưa?

Trang này trả lời từng câu, bằng miền `cluster` của dự án.

| Khái niệm | Câu hỏi nó trả lời | Ở đâu trong dự án |
|---|---|---|
| Replication | Nhiều máy giữ cùng dữ liệu bằng cách nào? | `StoreStateMachine`, `Replica` |
| Leader election | Ai được quyết định? | Apache Ratis, `Leadership` |
| Log | Mọi máy làm theo cùng thứ tự ra sao? | `Change`, `ChangeLog` |
| Quorum | Bao nhiêu máy đồng ý thì tính là xong? | Ratis |
| Fencing | Chặn máy chính cũ thế nào? | `SqlFence` |
| Idempotency | Làm hai lần có sao không? | `Replica.apply`, `Forwarder` |
| Linearizable read | Đọc có chắc là dữ liệu mới nhất không? | `RaftNode.confirm` |
| Failover | Đổi máy mất bao lâu, người dùng thấy gì? | `ForwardFilter` |

## 1. Cái khó gốc: im lặng có hai nghĩa

**Nói đơn giản.** Bạn nhắn tin cho An, không thấy trả lời. An hết pin, hay An đang đọc mà chưa kịp gõ, hay tin nhắn chưa tới? Từ phía bạn, ba trường hợp **trông giống hệt nhau**.

Máy tính cũng vậy. Trong một chương trình, gọi một hàm thì hoặc có kết quả, hoặc có lỗi. Qua mạng còn trường hợp thứ ba: **không biết**. Gần như mọi kỹ thuật trong trang này sinh ra để sống chung với chữ "không biết" đó.

> **Hay nhầm.** "Không trả lời sau 5 giây thì coi như chết." Có thể nó chỉ đang dọn bộ nhớ (GC, trang 2) hoặc ổ đĩa đang bận. Vài giây sau nó sống lại và làm tiếp việc dang dở, không biết rằng đã có người khác thay.

## 2. Ý chính: một cuốn sổ chung

**Nói đơn giản.** Ba kế toán giữ ba quyển sổ. Muốn ba quyển luôn giống nhau, đừng chép kết quả cho nhau. Hãy thống nhất **danh sách việc theo thứ tự**, rồi ai cũng tự làm theo từ đầu tới cuối. Cùng xuất phát, cùng việc, cùng thứ tự thì cùng kết quả.

Cách này tên là **replicated state machine** (máy trạng thái nhân bản). Cuốn danh sách gọi là **log** (nhật ký).

```text
nhật ký:  1 tạo kho "g1"   2 ghi An, Bình   3 ghi An→Bình   4 xóa Chi ...
             │                  │                 │
máy a  ──────┴──────────────────┴─────────────────┴──> kho giống nhau
máy b  ──────┴──────────────────┴─────────────────┴──> kho giống nhau
máy c  ──────┴──────────────────┴──> (đang theo sau một chút)
```

Trong dự án, mỗi dòng của nhật ký là một `Change`. Chỉ có năm loại:

```java
// store/log/Change.java
/** Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt. */
public sealed interface Change {
    /** Tạo một kho mới, còn trống. */
    record Create(String store) implements Change {}

    /** Chép cả một kho thành kho khác, dùng khi nhân bản đồ thị. */
    record Copy(String from, String to) implements Change {}

    /** Xóa hẳn một kho. */
    record Delete(String store) implements Change {}

    /** @param batches những gói ghi của RocksDB, được ghi hết hoặc không gói nào */
    record Write(String store, List<byte[]> batches) implements Change {}

    /** Không đổi gì, chỉ để máy nào thiếu một trong những kho này thì tự biết mà chép lại. */
    record Check(List<String> stores) implements Change {}

```

Lại là `sealed interface` cùng `record`, và `switch` không có `default`. Ba trang liền gặp cùng một mẫu, vì nó hợp với mọi danh sách "chỉ có đúng những loại này".

**Điều kiện sống còn:** làm theo phải ra kết quả **y hệt**. Vậy nội dung của `Write` không phải là "thêm người 25 tuổi" mà là **đúng những byte** RocksDB sẽ ghi. Nếu máy phụ tự tính lại, chỉ cần một lần lấy giờ hiện tại hay một số ngẫu nhiên là ba kho lệch nhau vĩnh viễn, và không ai biết.

Cả đồng hồ cũng vậy: thời điểm được máy chính ghi vào đầu mỗi thay đổi (`StoreStateMachine.Local.of`), máy phụ dùng số đó chứ không xem giờ của mình.

## 3. Raft: thống nhất cuốn sổ bằng số đông

Để ba máy thống nhất một danh sách, dự án dùng thuật toán **Raft**, qua thư viện Apache Ratis. Raft đặt ra ba quy tắc.

**Quy tắc 1: chỉ một người được viết.** Các máy bầu ra một **máy chính** (leader). Mọi thay đổi đi qua nó, nên thứ tự là do nó quyết.

**Quy tắc 2: xong nghĩa là quá nửa đã giữ.** Ba máy thì cần hai. Máy chính ghi vào sổ của mình, gửi cho hai máy kia, có thêm một máy trả lời "đã giữ" là tính xong.

Vì sao **quá nửa** mà không phải "tất cả"? Tất cả thì một máy hỏng là cả hệ đứng. Vì sao không phải "một"? Một thì máy đó hỏng là mất. Quá nửa có một tính chất đẹp: **hai nhóm quá nửa bất kỳ luôn có ít nhất một người chung**. Nhóm đã giữ thay đổi và nhóm bầu máy chính mới vì thế luôn gặp nhau ở một máy, nên máy chính mới không bao giờ thiếu việc đã báo xong.

| Số máy | Cần đồng ý | Chịu được mất |
|---|---|---|
| 1 | 1 | 0 |
| 2 | 2 | 0 |
| 3 | 2 | 1 |
| 4 | 3 | 1 |
| 5 | 3 | 2 |

Nhìn hàng 2 và hàng 4: thêm máy thứ hai hay thứ tư không giúp chịu hỏng tốt hơn. Vì vậy người ta dùng số lẻ.

**Quy tắc 3: nhiệm kỳ.** Mỗi lần bầu, số **nhiệm kỳ** (term) tăng một. Lệnh mang nhiệm kỳ cũ bị từ chối. Máy chính cũ sống lại, gửi lệnh với nhiệm kỳ 3 trong khi mọi người đã ở nhiệm kỳ 4, sẽ biết ngay mình đã hết vai.

Bầu cử bắt đầu khi máy phụ không nghe thấy máy chính sau một khoảng chờ. Khoảng đó được chọn **ngẫu nhiên** cho từng máy:

```java
// cluster/raft/RaftOptions.java
private static void elections(RaftProperties to, long timeout) {
    Rpc.setTimeoutMin(to, ms(timeout));
    Rpc.setTimeoutMax(to, ms(timeout * 2));
    Rpc.setFirstElectionTimeoutMin(to, ms(timeout / 2));
    Rpc.setFirstElectionTimeoutMax(to, ms(timeout));
}
```

Nếu mọi máy chờ đúng bằng nhau thì cả ba cùng ứng cử, cùng tự bầu cho mình, không ai đủ phiếu, rồi lại cùng làm lại. Một chút ngẫu nhiên phá thế hòa. Mẹo này cũng dùng khi thử lại một lời gọi thất bại (trang 5: hai giao dịch đụng nhau thì chờ một khoảng ngẫu nhiên).

### Mô phỏng nhỏ

Chương trình này không có mạng thật, nhưng có đủ hai ý: chỉ tính xong khi quá nửa đã giữ, và máy có nhiệm kỳ mới từ chối lệnh cũ.

```java
// Tự gõ: SoChung.java
import java.util.*;

public class SoChung {
    static class May {
        final String ten;
        final List<String> so = new ArrayList<>();
        int nhiemKy = 1;
        boolean song = true;

        May(String ten) {
            this.ten = ten;
        }

        boolean nhan(int kyCuaLenh, String viec) {
            if (!song || kyCuaLenh < nhiemKy) return false;
            nhiemKy = kyCuaLenh;
            so.add(viec);
            return true;
        }
    }

    static final List<May> CUM = List.of(new May("a"), new May("b"), new May("c"));

    static void ghi(String chinh, int ky, String viec) {
        long dongY = CUM.stream().filter(may -> may.nhan(ky, viec)).count();
        System.out.println(chinh + " (nhiệm kỳ " + ky + ") ghi '" + viec + "': " + dongY + "/3 -> " + (dongY >= 2 ? "xong" : "KHÔNG xong"));
    }

    public static void main(String[] args) {
        May c = CUM.get(2);
        ghi("a", 1, "An quen Bình");
        c.song = false;
        ghi("a", 1, "Bình quen Chi");
        c.song = true;
        System.out.println("b được bầu, nhiệm kỳ 2");
        CUM.forEach(may -> may.nhiemKy = 2);
        ghi("a", 1, "xóa hết");
        ghi("b", 2, "Dung quen An");
        CUM.forEach(may -> System.out.println(may.ten + ": " + may.so));
    }
}
```

Kết quả:

```text
a (nhiệm kỳ 1) ghi 'An quen Bình': 3/3 -> xong
a (nhiệm kỳ 1) ghi 'Bình quen Chi': 2/3 -> xong
b được bầu, nhiệm kỳ 2
a (nhiệm kỳ 1) ghi 'xóa hết': 0/3 -> KHÔNG xong
b (nhiệm kỳ 2) ghi 'Dung quen An': 3/3 -> xong
a: [An quen Bình, Bình quen Chi, Dung quen An]
b: [An quen Bình, Bình quen Chi, Dung quen An]
c: [An quen Bình, Dung quen An]
```

Nhìn máy `c`: nó **thiếu một việc ở giữa**. Đây là chỗ mô phỏng này còn sai so với Raft thật. Raft gửi kèm "việc liền trước là việc số mấy, nhiệm kỳ nào". Máy `c` thấy không khớp thì từ chối, và máy chính lùi lại gửi bù từ chỗ thiếu. Bài tập 1 yêu cầu bạn sửa chỗ này.

> **Vì sao không tự viết Raft?** Viết đúng Raft cho mọi trường hợp mất điện, đứt mạng, gửi trùng là việc nhiều năm. Dự án tự viết phần **của mình** (làm theo nhật ký thế nào) và dùng thư viện cho phần ai cũng cần giống nhau. Biết đủ để dùng đúng và biết nó hứa gì là đủ.

## 4. Đường đi của một lần ghi

Người dùng thêm cạnh An → Bình khi chạy ba máy:

1. Yêu cầu tới máy bất kỳ. Không phải máy chính thì `ForwardFilter` chuyển sang máy chính.
2. Giao dịch chạy như thường, gom các thay đổi vào bộ nhớ (trang 5).
3. Lúc chốt, thay vì ghi thẳng xuống kho, nó gọi `ChangeLog.append(...)`.
4. Ratis ghi vào sổ của máy chính và gửi cho hai máy kia. Quá nửa đã giữ thì gọi `applyTransaction` trên **từng máy**.
5. Mỗi máy làm theo. Máy chính trả lời người dùng.

```java
// store/log/ChangeLog.java
/**
// …
 * Nhật ký chung của các máy chủ. Chạy nhiều máy thì mọi thay đổi vào đây trước, theo một thứ tự duy nhất, rồi máy nào
 * cũng làm theo đúng thứ tự đó. Miền {@code cluster} cắm phần thật vào; chạy một máy thì không có.
 */
public interface ChangeLog {
```

Để ý vị trí của file này: `ChangeLog` nằm ở miền `store`, còn lớp thật `RaftNode` nằm ở miền `cluster`. Kho dữ liệu **không biết** có Raft. Nó chỉ biết "có một cuốn sổ thì tôi viết vào sổ trước". Chạy một máy thì không có cuốn sổ nào. Đây là chữ D trong SOLID (trang 4): phần lõi đặt ra giao diện, phần ngoài cắm vào.

`shortcut` là một tối ưu nhỏ mà khéo. Máy chính đã có sẵn giao dịch đang mở, chỉ cần chốt. Máy phụ không có, nên phải làm lại từ nội dung trong sổ. Cùng một dòng sổ, hai cách làm, một kết quả.

## 5. Làm lại mà không sao

**Nói đơn giản.** "Đặt đèn sang *bật*" làm mười lần vẫn là bật. "Bấm công tắc" làm hai lần thì đèn lại tắt. Việc loại thứ nhất gọi là **idempotent** (làm lại không đổi kết quả).

Khi không chắc đã làm hay chưa, cách chữa đơn giản nhất là làm lại. Nhưng chỉ dám làm lại nếu việc đó idempotent. Vì vậy `Replica` được viết để làm lại bao nhiêu lần cũng được:

```java
// store/engine/Replica.java
/**
// …
 * Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung. Làm lại một thay đổi đã làm rồi thì không
 * sao: mỗi kho nhớ mình đã theo tới đâu. Nhờ vậy máy tắt đột ngột chỉ cần đọc lại nhật ký từ một chỗ chắc chắn đã xuống
 * ổ đĩa.
 *
 * <p>Người gọi phải tự lo để mỗi lúc chỉ có một luồng ở trong lớp này, trừ {@link #flush}.
 */
public final class Replica {
// …
public void apply(Change change, long index, LongPredicate shortcut) {
    switch (change) {
        case Change.Create(String store) -> create(store);
        case Change.Copy(String from, String to) -> copy(from, to);
        case Change.Delete(String store) -> delete(store, index);
        case Change.Write(String store, List<byte[]> batches) -> {
            if (!dropped(store) && (shortcut == null || !shortcut.test(index))) {
                existing(store).follow(batches, index);
            }
        }
        case Change.Check(List<String> names) ->
            names.stream().filter(name -> !dropped(name)).forEach(this::existing);
    }
}
```

Mỗi kho nhớ **số thứ tự** của thay đổi cuối cùng nó đã theo. Gặp lại số nhỏ hơn hoặc bằng thì bỏ qua.

Lợi ích lớn: máy phụ **không cần chờ ổ đĩa** mỗi lần làm theo. Mất điện thì mở lại, đọc sổ từ một chỗ chắc chắn đã nằm trên đĩa, làm lại một đoạn. Đoạn đó có trùng cũng không sao. Chỉ có cuốn sổ là phải xuống đĩa ngay.

Kiểm thử *"máy phụ làm theo thì giống hệt, làm theo lần nữa cũng không khác"* trong `ReplicaTest` kiểm tra đúng tính chất này.

## 6. Hỏng thì dừng, đừng đoán

Trong `applyTransaction` có một chú thích đáng nhớ:

```java
// cluster/raft/StoreStateMachine.java
        if (local != null) {
            replica.apply(local.change(), index, local.shortcut());
        } else {
            replica.apply(Change.of(content), index, null);
        }
    } catch (MissingStoreException e) {
        LOG.warn("{}. Chép lại toàn bộ từ máy khác", e.getMessage());
        copyFromOthers(index);
    }
}
// Lỗi khác thì cứ để bay ra: Ratis dừng hẳn máy này. Bỏ qua một thay đổi rồi đi tiếp thì dữ liệu sai mà không
// ai biết.
updateLastAppliedTermIndex(entry.getTerm(), index);
```

Bản năng của người mới là bọc `try/catch` rồi ghi nhật ký lỗi và **đi tiếp**. Ở đây, bỏ qua một thay đổi rồi đi tiếp nghĩa là từ đó về sau kho của máy này sai, mà không có gì báo hiệu. Một máy dừng hẳn thì hai máy kia vẫn chạy, và người quản trị thấy ngay. **Dừng rõ ràng tốt hơn sai âm thầm.**

Còn thiếu cả một kho (`MissingStoreException`) thì có cách chữa chắc chắn: chép trọn bộ từ máy khác. Nên đó là lỗi duy nhất được bắt.

## 7. Chặn máy chính cũ: fencing

**Nói đơn giản.** Giám đốc mới nhận chức, nhưng giám đốc cũ đang đi công tác, chưa biết tin, vẫn ký giấy. Nhắn tin bảo ông ấy thôi thì chưa chắc tới. Cách chắc chắn: **đổi con dấu ở văn thư**. Giấy mang dấu cũ thì văn thư không nhận.

Với các kho đồ thị, Raft tự lo. Nhưng tài khoản, danh mục, lịch sử nằm ở PostgreSQL dùng chung, ngoài tầm của Raft. Lớp `SqlFence` làm con dấu ở đó:

```java
// cluster/raft/SqlFence.java
/**
// …
 * Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi,
 * kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay. Bảng {@code cluster_leader} cho biết tới lượt ai
 * (<i>Fencing Token</i>). Kết nối nào mở ra cũng xem bảng này trước, không phải lượt mình thì chỉ được đọc; câu lệnh đó
 * nằm trong {@code application-cluster.properties}. Kết nối đã mở từ trước thì bị cắt.
 */
@Component
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class SqlFence {
// …
void takeOver(Runnable confirm) {
    try (Connection sql = DriverManager.getConnection(url, login)) {
        long turn;
        do {
            turn = turn(sql);
            // Hỏi sau khi đọc lượt: máy chính mới hơn mà đã giành lượt thì lượt đã tăng, và câu lệnh bên dưới không
            // sửa được dòng nào.
            confirm.run();
        } while (!claim(sql, turn));
        cutOthers(sql);
    } catch (SQLException e) {
        throw new IllegalStateException("Chưa giành được quyền ghi vào cơ sở dữ liệu SQL", e);
    }
    dropOwnConnections();
}
// …
private boolean claim(Connection sql, long turn) throws SQLException {
    try (PreparedStatement claim =
            sql.prepareStatement("update cluster_leader set server = ?, turn = turn + 1 where turn = ?")) {
        claim.setString(1, id);
        claim.setLong(2, turn);
        return claim.executeUpdate() == 1;
    }
}
```

Bốn bước:

1. **Giành lượt.** `update … set turn = turn + 1 where turn = ?`. Hai máy cùng giành thì chỉ một câu sửa được một dòng, câu kia sửa 0 dòng. Đây là khóa lạc quan ở trang 5, dùng vào việc khác.
2. **Hỏi lại** `confirm()`: tôi còn là máy chính không? Thứ tự rất quan trọng, và chú thích trong mã nói vì sao.
3. **Cắt kết nối cũ.** Kết nối mở từ trước không biết đã đổi lượt.
4. **Kết nối mới tự xem lượt** ngay khi mở, không phải lượt mình thì chỉ được đọc. Câu lệnh đó nằm trong `application-cluster.properties`.

Con số `turn` chính là **fencing token**: một số chỉ tăng, ai cầm số cũ thì bị từ chối.

```java
// Tự gõ: ConDau.java
public class ConDau {
    static class VanThu {
        private long luotMoiNhat;

        synchronized boolean dong(String ai, long luot, String giay) {
            boolean nhan = luot >= luotMoiNhat;
            if (nhan) luotMoiNhat = luot;
            System.out.println(ai + " cầm lượt " + luot + ", " + giay + ": " + (nhan ? "nhận" : "TỪ CHỐI, đã có lượt " + luotMoiNhat));
            return nhan;
        }
    }

    public static void main(String[] args) {
        VanThu vanThu = new VanThu();
        vanThu.dong("a", 1, "tạo tài khoản An");
        vanThu.dong("b", 2, "tạo tài khoản Bình");
        vanThu.dong("a", 1, "xóa tài khoản An");
        vanThu.dong("b", 2, "tạo tài khoản Chi");
    }
}
```

Kết quả:

```text
a cầm lượt 1, tạo tài khoản An: nhận
b cầm lượt 2, tạo tài khoản Bình: nhận
a cầm lượt 1, xóa tài khoản An: TỪ CHỐI, đã có lượt 2
b cầm lượt 2, tạo tài khoản Chi: nhận
```

> **Bài học.** Đừng cố làm cho máy cũ biết mình đã hết vai. Hãy làm cho **nơi nhận** từ chối nó. Quyền quyết định phải nằm ở phía giữ dữ liệu.

## 8. Đọc cũng phải cẩn thận

Máy chính cũ chưa biết mình bị thay. Có người hỏi "An quen ai?", nó trả lời bằng dữ liệu của mười giây trước. Không hỏng gì, nhưng **sai**: người dùng vừa thêm một cạnh ở máy mới mà hỏi lại không thấy.

Trước khi trả lời, máy chính hỏi các máy kia: "tôi còn là máy chính chứ?". Quá nửa gật thì mới trả lời.

```java
// cluster/raft/RaftNode.java
/** Chắc chắn máy này vẫn là máy chính ngay lúc này, chứ không phải đã bị thay mà chưa biết. */
public void confirm() {
    try {
        ask(request(Message.EMPTY, RaftClientRequest.readRequestType()));
    } catch (IOException e) {
        throw new NotLeadingException();
    }
}
```

Cách đọc như vậy tên là **linearizable**: ai cũng thấy hệ thống như thể chỉ có một máy. Hỏi mỗi lần thì chậm, nên cấu hình bật thêm **leader lease**: quá nửa vừa gật thì trong một khoảng ngắn khỏi hỏi lại, vì trong khoảng đó họ hứa không bầu người khác.

| Mức | Hứa gì | Giá |
|---|---|---|
| Linearizable | Luôn thấy lần ghi mới nhất đã xong | Phải hỏi quá nửa |
| Eventual | Cuối cùng sẽ giống nhau, lúc này có thể cũ | Đọc ngay ở máy gần nhất |

Hiện dự án chọn mức chặt cho mọi câu: **máy chính trả lời hết, máy phụ chỉ dự phòng**. Đơn giản và đúng, đổi lại thêm máy không làm câu đọc nhanh hơn. Đây là một đánh đổi được ghi rõ trong tài liệu thiết kế, không phải chuyện bị quên.

> **Định lý CAP trong một câu.** Khi mạng đứt đôi, bạn phải chọn: từ chối trả lời để không sai, hoặc trả lời và chấp nhận có thể sai. Dự án chọn vế đầu. Kiểm thử *"chỉ còn một máy trong ba thì không ghi được, chứ không tự ghi một mình"* chốt lựa chọn đó.

## 9. Nhận vai và thôi vai

Được bầu chưa phải là làm việc được ngay. `Leadership` canh mỗi 0,1 giây và làm đủ các bước theo thứ tự:

```java
// cluster/raft/Leadership.java
private void takeOver(long now) {
    long start = System.nanoTime();
    try {
        sql.takeOver(node::confirm);
        long sqlDone = System.nanoTime();
        node.allowWrites(true);
        events.publishEvent(new LeadershipTaken(node.latest()));
        node.announceStores();
        node.serve(true);
        term = now;
        failures = 0;
```

`LeadershipTaken` và `LeadershipLost` là hai sự kiện của Spring (trang 3). Nhiều miền nghe chúng: `task` chạy lại tác vụ dở, `ingest` mở lại luồng Kafka, `catalog` bỏ bộ nhớ đệm. Miền `cluster` không biết ai đang nghe. Chạy một máy thì `SingleServer` cũng phát đúng `LeadershipTaken` đó lúc khởi động, nên **các miền khác không cần hai cách viết** cho hai kiểu chạy.

Những việc theo lịch (`@Scheduled`) cũng chỉ được chạy ở máy chính, nếu không ba máy sẽ sao lưu ba lần. Thay vì sửa từng việc, `LeaderOnlySchedules` bọc bộ lập lịch lại:

```java
// cluster/raft/LeaderOnlySchedules.java
private Runnable onlyLeading(Runnable task) {
    return () -> {
        if (node.leading()) {
            task.run();
        }
    };
}
```

Tắt máy có chủ ý thì **nhường vai trước** (`destroy`), để máy khác thay ngay, khỏi phải chờ hết giờ mới bầu.

## 10. Người dùng thấy gì khi đổi máy chính

Người dùng không nên biết có mấy máy. `ForwardFilter` đứng ngoài cùng, nhận yêu cầu ở máy nào cũng được:

- Đang là máy chính: tự trả lời.
- Không phải: chuyển nguyên vẹn sang máy chính.
- Đang bầu: chờ tối đa 15 giây rồi mới báo 503.

Phần khó nhất là **đứt giữa chừng**. Đã gửi đi, chưa thấy trả lời:

```java
// cluster/web/Forwarder.java
} catch (IOException | InterruptedException e) {
    boolean unsent = e instanceof ConnectException || e instanceof HttpConnectTimeoutException;
    if (!response.isCommitted() && (unsent || HttpMethod.GET.matches(request.getMethod()))) {
        return false;
    }
    throw new NotLeadingException(
            "Máy chính vừa dừng giữa lúc đang làm, không biết việc này đã "
                    + "xong hay chưa. Hãy xem lại rồi thử lại",
            e);
```

| Tình huống | Làm gì | Vì sao |
|---|---|---|
| Chưa nối được | Thử lại | Chắc chắn chưa có gì xảy ra |
| Đứt giữa chừng, yêu cầu là `GET` | Thử lại | Đọc hai lần vô hại |
| Đứt giữa chừng, yêu cầu ghi | **Báo là không biết** | Tự gửi lại có thể thêm hai lần |

Nhiều hệ thống trả lời đại "thất bại" ở hàng cuối. Người dùng bấm lại, và có hai cạnh. Nói thật rằng "không biết, hãy xem lại" kém đẹp hơn nhưng đúng.

**Phiên đăng nhập.** Phiên nằm trong bộ nhớ của máy chính thì đổi máy là mọi người bị đăng xuất. Khi chạy cụm, **Spring Session** chuyển phiên sang **Redis** dùng chung. Mã nghiệp vụ không đổi một dòng: vẫn là `HttpSession`, chỉ khác nơi cất. Chạy một máy thì phần đó tắt hẳn, khỏi phải cài Redis.

## 11. Máy tụt lại quá xa

Sổ không thể dài mãi. Các kho đã xuống đĩa an toàn thì phần sổ cũ được bỏ đi. Máy tắt một tuần rồi bật lại, đòi việc số 1.000 trong khi sổ chỉ còn từ số 90.000, thì phải **chép trọn bộ kho** (snapshot) rồi theo tiếp từ đó.

`FullCopy` làm việc đó qua HTTP. Nhờ file SST không bao giờ sửa (trang 5), máy chính chụp được một bản mà gần như không phải dừng.

Lấy hình ảnh này để nhớ: nghỉ học một hôm thì chép bài thiếu. Nghỉ cả tháng thì photo cả quyển vở.

## 12. Kiểm thử một hệ phân tán

Đây là phần khó kiểm thử nhất. `RaftNodeTest` dựng **ba máy thật trong một tiến trình** (lớp `Trio`), rồi phá:

- Tắt máy chính, xem hai máy kia có tiếp tục và máy cũ bật lại có theo kịp không.
- Xóa sạch thư mục dữ liệu của một máy.
- Tắt hai trong ba máy, xem máy còn lại có biết dừng không.
- Đổi máy chính ba lần **trong lúc** sáu luồng ghi và hai luồng đọc.

Bài cuối đáng đọc nhất, vì cách phát biểu điều cần kiểm tra:

```java
// cluster/raft/RaftNodeTest.java
Set<String> before = Set.copyOf(done);
Machine asked = leader.get();
RaftNode node = asked.node;
Set<String> seen = new HashSet<>();
boolean answered = node != null
        && tried(() -> {
            node.confirm();
            seen.addAll(rows(asked, "a").keySet());
        });
if (!answered) {
    continue;
}
assertThat(seen).as("đọc ở máy chính").containsAll(before);
```

"Trước khi hỏi, ghi lại những việc đã báo xong. Hỏi xong, câu trả lời phải chứa đủ những việc đó." Không cần biết thứ tự các luồng ra sao. Đó là một **bất biến**: điều luôn đúng dù chuyện gì xảy ra.

**Nói cho đúng về mức độ kiểm tra.** `RaftNodeTest` chạy ba máy trên một máy tính. Phần chặn PostgreSQL và việc nhận vai đầy đủ được thử bằng tay với ba tiến trình thật trên một máy, đổi máy chính mất khoảng 2,5 giây. **Chưa ai chạy cụm này trên ba máy riêng qua mạng thật.** Khi trình bày dự án, hãy nói đúng như vậy.

Chạy thử:

```text
cd graph-server
mvn test -Dtest=RaftNodeTest
```

## 13. Sai lầm hay gặp về hệ phân tán

| Tưởng là | Thật ra |
|---|---|
| Mạng luôn thông | Đứt, chậm, gửi trùng, tới sai thứ tự |
| Đồng hồ các máy bằng nhau | Lệch vài giây là thường, có lúc chạy lùi |
| Không trả lời là đã chết | Có thể chỉ đang chậm |
| Thêm máy là nhanh hơn | Ghi thường **chậm hơn**, vì phải chờ quá nửa |
| Gửi lại cho chắc | Chỉ khi việc đó làm lại không sao |

## 14. Bài tập

1. Sửa `SoChung`: mỗi lệnh mang theo số thứ tự. Máy nào thấy sổ mình ngắn hơn thì từ chối, và máy chính gửi bù phần thiếu.
2. Bảy máy thì cần mấy máy đồng ý? Chịu được mất mấy máy?
3. Việc nào idempotent: `SET n.tuổi = 26`; `SET n.tuổi = n.tuổi + 1`; `CREATE (n)`; `MERGE (n {tên:'An'})`; `DELETE n`?
4. Vì sao trong `SqlFence.takeOver`, phải đọc `turn` **trước** rồi mới hỏi `confirm`? Thử đổi thứ tự và tìm một tình huống hỏng.
5. Vì sao `ForwardFilter` không chuyển tiếp một yêu cầu đã được máy khác chuyển tới?

### Lời giải

1. Thêm tham số `int thu`, trong `nhan` kiểm tra `so.size() == thu`. Sai thì trả về số dòng mình đang có. Máy chính lấy `sổMình.subList(sốĐó, thu)` gửi trước, rồi gửi lại lệnh.
2. Cần 4, chịu được mất 3.
3. Idempotent: `SET n.tuổi = 26`, `MERGE`, `DELETE`. Không: `+ 1` và `CREATE`.
4. Giả sử hỏi trước: "tôi còn là máy chính" → đúng. Ngay sau đó máy khác được bầu và giành lượt 5 → 6. Bây giờ ta mới đọc `turn` được 6 và giành thành 7. Máy cũ đã cướp lượt của máy mới. Đọc trước thì ta cầm số 5, và câu `where turn = 5` không sửa được dòng nào.
5. Trong lúc đổi vai, máy a có thể tưởng b là máy chính, còn b tưởng a. Hai máy sẽ đẩy qua đẩy lại mãi. Máy nhận trả lời "tôi không phải", và máy gửi tự tìm tiếp.

## 15. Nhớ lại nhanh

- Qua mạng có ba kết cục: được, hỏng, và **không biết**.
- Cùng xuất phát, cùng việc, cùng thứ tự thì cùng kết quả.
- Quá nửa: hai nhóm quá nửa luôn có người chung.
- Số chỉ tăng (nhiệm kỳ, lượt) là cách nhận ra người cũ. Nơi giữ dữ liệu phải là nơi từ chối.
- Làm lại được thì mới dám làm lại.
- Dừng rõ ràng tốt hơn sai âm thầm.

[Trang sau](09-du-lieu.md): đưa dữ liệu từ file Excel và bảng SQL vào đồ thị, và báo mỗi thay đổi ra ngoài qua Kafka.

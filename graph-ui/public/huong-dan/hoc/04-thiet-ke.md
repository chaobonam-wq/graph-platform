# Thiết kế phần mềm: SOLID, mẫu thiết kế, chia miền

Mã chạy được là điều kiện cần. Trang này nói về phần khó hơn: **viết sao cho sáu tháng sau vẫn sửa được**. Mỗi nguyên lý đi kèm một chỗ có thật trong dự án, và có cả những chỗ dự án làm chưa tốt để bạn luyện mắt.

Muốn xem bức tranh tổng thể (15 miền là gì, gọi nhau ra sao) thì đọc [Kiến trúc](../kien-truc.md) và [Mã nguồn](../source.md) trước. Trang này đi vào **vì sao** lại chia như vậy.

## 1. Hai từ cần nhớ: gắn kết và ràng buộc

- **Gắn kết cao** (high cohesion): những thứ hay thay đổi cùng nhau thì ở cạnh nhau. Dao, thớt để trong bếp, không để dao trong phòng ngủ.
- **Ràng buộc lỏng** (loose coupling): thay một thứ thì ít thứ khác phải thay theo. Thay bóng đèn không cần đục tường.

Mọi nguyên lý phía dưới chỉ là cách cụ thể để đạt hai điều này.

**Phép thử nhanh** khi nhìn một thiết kế: "muốn đổi X thì phải mở mấy file?". Trong dự án, đổi cách xếp byte của đỉnh và cạnh trên đĩa thì chỉ mở `ElementCodec.java`, vì chú thích đầu lớp đã nói rõ: mọi hiểu biết về cách xếp byte nằm ở đây.

## 2. SOLID qua năm chỗ có thật

### S: mỗi lớp một lý do để thay đổi

Ghi một cạnh cần nhiều việc: kiểm quyền, kiểm giá trị, kiểm hai đầu, gộp giá trị cũ, tính hạn dùng. Dự án không nhét hết vào một lớp:

| Lớp trong `graphdata/write` | Lý do duy nhất để sửa nó |
|---|---|
| `WritePermissions` | Đổi luật ai được ghi gì |
| `PropertyValidator` | Đổi luật giá trị thế nào là hợp lệ |
| `EndpointValidator` | Đổi luật về hai đầu của cạnh |
| `PropertyMerger` | Đổi cách gộp giá trị cũ và mới |
| `ExpirationPolicy` | Đổi cách tính hạn dùng |
| `EdgeWriter` | Đổi **thứ tự** các bước |

`EdgeWriter.add` vì vậy đọc như một danh sách việc cần làm:

```java
// graphdata/write/EdgeWriter.java
context.permissions().write(label, values);
Map<String, Object> properties = context.properties().combine(label, Map.of(), values);
EdgeId id = id(label, source, target, properties::get);
context.ends().require(label, id);
```

> **Đừng hiểu sai.** "Một lý do để thay đổi" không phải là "một phương thức". Chia quá nhỏ thì phải mở mười file mới hiểu một việc.

### O: thêm được mà không phải sửa cái cũ

Hệ thống hiểu hai ngôn ngữ là Cypher và Gremlin. Chỗ chọn bộ máy không có `if` nào:

```java
// query/application/QueryEngines.java
QueryEngines(List<QueryEngine> engines) {
    this.engines = engines.stream().collect(Collectors.toMap(QueryEngine::language, Function.identity()));
}

QueryAnswer run(LimitedGraphSession graph, Query query) {
    QueryAnswer queryAnswer = new QueryAnswer(graph);
    engines.get(query.language()).run(graph, query, queryAnswer);
    return queryAnswer.finish();
}
```

Mai có ngôn ngữ thứ ba thì viết thêm một lớp `implements QueryEngine`, lớp này giữ nguyên. Tác vụ nền (`TaskHandler`), thuật toán (`LocalAlgorithm`) và thông tin thêm của đồ thị (`GraphDetail`) đều theo cách đó.

### L: lớp con thay được lớp cha

`StoreReader` có hai lớp con: `SnapshotReader` đọc ảnh chụp, `StoreTransaction` đọc trong giao dịch. Mã đọc đỉnh nhận `StoreReader` và chạy đúng với cả hai, không hỏi "bạn là loại nào".

Dấu hiệu **vi phạm** nguyên lý này: lớp con ném "không hỗ trợ" ở phương thức mà lớp cha đã hứa, hoặc bạn phải viết `if (x instanceof …)` để xử lý riêng một lớp con.

### I: đừng bắt người ta nhận thứ họ không cần

Trang 1 đã nói về `GraphCatalog`, `GraphLifecycle`, `GraphSettings`. Một lớp thực hiện năm hợp đồng, mỗi miền chỉ nhìn thấy hợp đồng mình cần.

### D: phụ thuộc vào hợp đồng, không phụ thuộc vào chi tiết

Miền `store` cần ghi nhật ký chung khi chạy nhiều máy. Phần lo nhiều máy là miền `cluster` dùng thư viện Ratis. Nếu `store` gọi thẳng `cluster` thì ai chỉ chạy một máy cũng phải kéo theo Ratis, và hai miền dính vào nhau.

Cách làm: `store` đặt ra hợp đồng `ChangeLog` theo **ý của mình**, `cluster` thực hiện. Không có cụm thì `log` là `null` và kho tự ghi:

```java
// store/session/StoreTransaction.java
* @param log nhật ký chung của các máy chủ, null nếu chỉ có một máy
// …
record Target(
        String name,
        TransactionDB db,
        Map<Table, ColumnFamilyHandle> tables,
        ColumnFamilyHandle marks,
        WriteOptions writing,
        ChangeLog log) {
```

Mũi tên phụ thuộc đi từ `cluster` xuống `store`, ngược với hướng gọi lúc chạy. Đó là chữ "đảo ngược" trong tên nguyên lý.

## 3. Mẫu thiết kế, gặp ở đâu trong dự án

**Nói đơn giản.** Mẫu thiết kế là tên gọi chung cho những cách giải đã được nhiều người dùng. Biết tên giúp nói chuyện nhanh, chứ không phải để cố nhét vào mã.

| Mẫu | Ý tưởng | Chỗ có thật |
|---|---|---|
| Strategy | Nhiều cách làm cùng một việc, chọn lúc chạy | `QueryEngine`: Cypher hoặc Gremlin |
| Registry | Tự ghi danh để người khác tra theo tên | `LocalAlgorithms`, `GlobalAlgorithms` |
| Adapter | Đổi hình dạng để hai bên khớp nhau | `GremlinGraph` cho TinkerPop thấy đồ thị của mình |
| Repository | Giấu cách cất giữ sau một danh sách | `GraphRepository`, `TaskRepository` |
| Observer | Báo tin, ai quan tâm thì nghe | `GraphCreated`, `SchemaChangeListener` |
| Proxy | Lớp bọc làm thêm việc trước và sau | `@Transactional`, `@Allow` |
| Template Method, Callback | Khung cố định, phần giữa do người gọi đưa vào | `GraphStore.write(work)` |
| Command | Biến một việc thành dữ liệu để cất và làm lại | `Change` trong nhật ký chung |
| Null Object | Một đối tượng "không làm gì" thay cho `null` | `HelperThreads.NONE` |
| Facade | Một cửa vào cho cả cụm lớp phức tạp | `GraphSessions` |
| Write-Behind | Gom nhiều lần ghi nhỏ thành một | `WriteBehind` |
| Transactional Outbox | Ghi tin cùng lúc với dữ liệu, gửi sau | `OutboxService` |

Ba mẫu dưới đây đáng đọc kỹ.

### Command: việc cần làm cũng là dữ liệu

Khi chạy nhiều máy, máy chính không thể nói "hãy làm như tôi". Nó phải gửi đi một thứ ghi lại được. Vì vậy mỗi thay đổi của kho là một record:

```java
// store/log/Change.java
public sealed interface Change {
    /** Tạo một kho mới, còn trống. */
    record Create(String store) implements Change {}

    /** Chép cả một kho thành kho khác, dùng khi nhân bản đồ thị. */
    record Copy(String from, String to) implements Change {}

    /** Xóa hẳn một kho. */
    record Delete(String store) implements Change {}

    /** @param batches những gói ghi của RocksDB, được ghi hết hoặc không gói nào */
    record Write(String store, List<byte[]> batches) implements Change {}

```

Máy khác nhận về rồi làm lại, `switch` tách luôn các phần bên trong:

```java
// store/engine/Replica.java
switch (change) {
    case Change.Create(String store) -> create(store);
    case Change.Copy(String from, String to) -> copy(from, to);
    case Change.Delete(String store) -> delete(store, index);
```

Vì việc đã thành dữ liệu nên có thể: ghi xuống đĩa, gửi qua mạng, làm lại sau khi mất điện, đếm xem đã làm tới đâu.

### Null Object: bớt một câu `if` ở mọi nơi

Câu truy vấn nặng có thể mượn luồng khác giúp. Có lúc không có ai giúp. Thay vì để `helpers` là `null` và hỏi ở khắp nơi, dự án có một "người giúp việc không bao giờ rảnh":

```java
// execution/session/HelperThreads.java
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

### Adapter: để thư viện ngoài hiểu mình

TinkerPop biết chạy câu Gremlin nhưng chỉ làm việc với interface `Graph` của nó. Dự án viết `GremlinGraph`, một lớp mang hình dạng TinkerPop muốn, bên trong gọi về phần đọc ghi của mình. Đổi lại, dự án có trọn ngôn ngữ Gremlin mà không phải viết bộ phân tích nào.

## 4. Chia miền: mỗi miền một thứ tiếng

**Nói đơn giản.** Trong bệnh viện, "ca" với phòng mổ là một cuộc phẫu thuật, với phòng nhân sự là một buổi trực. Cố dùng chung một định nghĩa thì cả hai cùng rối. **Miền nghiệp vụ** (bounded context) là vùng mà một từ chỉ có một nghĩa.

Cũng vậy, "đồ thị" trong dự án có hai nghĩa:

- Với `catalog`: một dòng trong danh mục, có tên, có người tạo, có phiên bản.
- Với `graphdata`: một kho đầy đỉnh và cạnh.

Nên có hai miền. `catalog` không biết đỉnh là gì, `graphdata` không biết đồ thị được đặt tên ra sao.

**Ranh giới được viết thành mã.** Mỗi miền khai báo mình được gọi ai, tới tận từng phần:

```java
// catalog/package-info.java
@ApplicationModule(
        allowedDependencies = {
            "auth::api",
            "auth::model",
            "cluster::event",
            "store",
            "store::error",
            "web::api",
            "shared",
            "shared::error"
        })
package vn.graphplatform.catalog;
```

`"auth::api"` nghĩa là chỉ được dùng phần `api` của miền `auth`. Gọi vào bên trong thì bài kiểm thử báo lỗi ngay:

```java
// ModuleTest.java
@DisplayName("CHU-2: miền chỉ gọi những miền đã khai báo, không vòng, không đụng phần riêng của miền khác")
void boundaries() {
    ApplicationModules.of(GraphPlatformApplication.class).verify();
}
```

Cả lớp `ModuleTest` có tám bài như vậy, đáng đọc trọn vẹn:

| Bài | Giữ điều gì |
|---|---|
| `boundaries` | Miền chỉ gọi những miền đã khai, không gọi vòng |
| `noCyclesInside` | Các thư mục trong một miền cũng không gọi vòng |
| `contractsStandAlone` | `api`, `model`, `event` không gọi vào phần thực hiện |
| `thinControllers` | Controller không đụng thẳng vào SQL hay RocksDB |
| `plainJavaInside` | Luật nghiệp vụ chỉ là Java thuần |
| `domainKnowsNoService` | Phần lõi không biết ai dùng nó |
| `coreKnowsNoHttp` | Lõi không dính tới HTTP, kể cả đi vòng |
| `smallFolders` | Thư mục quá 15 file thì phải xem lại |

**Bài học lớn:** quy tắc chỉ nằm trong tài liệu thì vài tháng sau không ai theo. Quy tắc có máy canh thì sống mãi.

## 5. Vì sao cấm gọi vòng

A gọi B, B gọi A. Lúc đó:

- Muốn hiểu A phải hiểu B, muốn hiểu B phải hiểu A.
- Không kiểm thử riêng được cái nào.
- Không tách được cái nào ra.

Khi hai miền **có vẻ** cần nhau, có ba cách gỡ. Dự án dùng cả ba:

| Cách | Khi nào | Ví dụ |
|---|---|---|
| Miền dưới chừa sẵn interface, miền trên cắm vào | Miền dưới cần kết quả ngay | `GraphDetail`, `TaskHandler` |
| Miền dưới phát sự kiện | Miền dưới chỉ cần báo tin | `GraphDeleted`: miền nào có dữ liệu của đồ thị đó thì tự dọn |
| Dời phần dùng chung xuống dưới | Cả hai cùng cần một thứ nhỏ | `shared`, `web/api` |

## 6. Hexagonal: lõi ở giữa, công nghệ ở ngoài

`graphdata/write` không có chữ `org.springframework` nào. Nó không biết mình được gọi từ web, từ tác vụ nền hay từ kiểm thử. Bài `plainJavaInside` ở trên canh việc đó.

Được gì? Bài kiểm thử của lõi chạy trong vài phần nghìn giây, không cần khởi động ứng dụng. Và khi Spring đổi lớn ở bản sau, phần khó nhất của dự án không phải sửa.

Miền `schema` cũng vậy: mọi luật về cấu trúc nằm ở một lớp Java thuần, làm việc trên **bản nháp**:

```java
// schema/domain/SchemaDraft.java
 * Bản nháp của schema trong một lần đổi. Lớp này không biết SQL: tầng {@code application} đọc schema ra thành bản nháp,
 * gọi các hàm ở đây để sửa, rồi lưu lại những phần đã khác.
 *
 * <p>Bản nháp là nơi duy nhất giữ trạng thái: các khai báo, bộ đếm số hiệu và những việc cần báo cho miền khác. Luật
 * nào không cần trạng thái ấy thì nằm ở {@link PropertyRules}, {@link LabelRules}, {@link IndexRules},
 * {@link CommonRules}.
 */
public final class SchemaDraft {
```

Trình tự là: đọc cấu trúc hiện tại thành bản nháp, sửa bản nháp theo luật, lưu phần đã khác. Luật sai ở giữa thì bỏ bản nháp, chưa có gì bị hỏng.

> **Nói cho đúng tên.** Dự án là **Modular Monolith** (một khối, chia miền rõ), bên trong mỗi miền xếp lớp theo tinh thần **Hexagonal**. Nó không phải microservices.

## 7. Một khối hay nhiều dịch vụ nhỏ?

| | Một khối chia miền | Microservices |
|---|---|---|
| Gọi nhau | Gọi phương thức, nhanh và chắc chắn tới | Qua mạng, có thể chậm, có thể mất |
| Giao dịch | Một giao dịch SQL chung | Phải tự lo khi một nửa thành công |
| Triển khai | Một file `.jar` | Nhiều dịch vụ, cần công cụ quản lý |
| Mở rộng | Nhân cả khối lên | Nhân riêng phần nặng |
| Hợp với | Nhóm nhỏ, một sản phẩm | Nhiều nhóm, nhịp phát hành khác nhau |

Dự án chọn một khối. Vì ranh giới đã rõ nên sau này muốn tách miền `ai` thành dịch vụ riêng thì phần việc chính là thay lời gọi phương thức bằng lời gọi mạng, chứ không phải gỡ một mớ dây rối.

## 8. Đặt tên và chú thích

Vài thói quen bạn sẽ thấy lặp lại khắp nơi:

- **Tên phương thức nói kết quả, không nói cách làm**: `visible(stored)`, `leading()`, `frozen()`.
- **Chú thích nói vì sao, không nói cái gì.** So hai câu:

```java
// Tăng i lên 1                                   ← thừa, mã đã nói rồi
// Hỏi phiên bản trước khi đếm: có ai ghi trong lúc đếm thì kết quả bị coi là cũ   ← đáng giá
```

- **Hằng số có tên và có lý do.** Không ai hiểu `if (n > 15)`, nhưng `MOST_FILES = 15` kèm chú thích thì hiểu.
- **Phương thức ngắn.** Một nửa số phương thức trong dự án dài không quá 6 dòng. Checkstyle báo lỗi khi có phương thức quá 50 dòng, không tính dòng trống và chú thích.

## 9. Những chỗ dự án làm chưa đẹp

Đọc mã tốt để bắt chước, đọc mã chưa tốt để luyện mắt. Hãy mở từng chỗ và thử nghĩ cách cải thiện:

| Chỗ | Vấn đề | Gợi ý |
|---|---|---|
| `BackupService` | Hàm khởi tạo nhận 8 thứ, đúng bằng mức Checkstyle cho phép | Tách phần tạo bản sao lưu và phần khôi phục |
| `Evaluator` trong `query/cypher/eval` | File dài nhất dự án, hơn 550 dòng | Mỗi loại biểu thức một hàm ngắn nên vẫn đọc được. Thêm loại biểu thức mới thì nên tách nhóm, như `Functions` đã tách ra |

> **Khi nào thì nên sửa?** Không phải vì nó xấu, mà khi bạn **sắp phải thêm việc** vào đúng chỗ đó. Sửa cho gọn trước, rồi mới thêm.

## 10. Bài tập

1. Bạn cần gửi thư mỗi khi một tác vụ hỏng. Gọi thẳng từ `TaskRunner` thì sai ở đâu? Thiết kế lại.
2. Có người viết `class PdfVertex extends Vertex` rồi ném lỗi ở `properties()`. Vi phạm chữ nào trong SOLID? Vì sao trình biên dịch vốn đã không cho làm vậy?
3. Mở `graphdata/package-info.java`, đọc danh sách được phép gọi. Vì sao không có `query`?
4. Vẽ sơ đồ ba ô cho cặp `store` và `cluster`: mũi tên gọi lúc chạy, và mũi tên phụ thuộc trong mã.
5. Tìm trong dự án một mẫu Strategy chưa có trong bảng ở mục 3.

### Lời giải

1. `TaskRunner` phải biết tới thư, cấu hình máy chủ thư, và một lỗi gửi thư có thể làm hỏng việc chạy tác vụ. Nên phát một sự kiện `TaskFailed`, lớp gửi thư nghe sự kiện đó.
2. Chữ L. `Vertex` là record nên vốn là `final`, không kế thừa được, và `Element` là `sealed` chỉ cho `Vertex` với `Edge`.
3. `query` nằm trên `graphdata`: truy vấn cần đọc đỉnh, còn đọc đỉnh không cần biết câu truy vấn. Có mặt ở đây thì thành vòng.
4. Lúc chạy: `store` gọi `ChangeLog.append`, mã thật nằm ở `cluster`. Trong mã: `cluster` phụ thuộc vào `store` (nơi khai `ChangeLog`), `store` không biết `cluster`.
5. Ví dụ các nguồn dữ liệu trong `ingest/connector`: `DatabaseSource`, `KafkaSource`, `HdfsSource` cùng một hợp đồng, chọn theo loại nguồn. Hoặc cách gộp giá trị `Merge` khi nhập trùng đỉnh.

## 11. Nhớ lại nhanh

- Thứ hay đổi cùng nhau thì ở cùng nhau.
- Phụ thuộc chỉ đi một chiều, và có máy canh.
- Muốn mở rộng thì chừa sẵn interface, đừng chừa sẵn `if`.
- Việc cần cất lại, gửi đi hoặc làm lại thì biến nó thành dữ liệu.
- Biết tên mẫu để nói chuyện, đừng thêm mẫu chỉ để có mẫu.

[Trang sau](05-luu-tru.md): cạnh "An quen Bình" nằm trên đĩa thành những byte nào.

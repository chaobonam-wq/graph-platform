# Kiến trúc source code

Dành cho người sắp mở mã nguồn lần đầu. Đọc xong bạn biết: có những thư mục nào, một tính năng gồm những file nào, muốn sửa một chỗ thì mở đâu, và thêm một tính năng mới theo các bước nào.

Nên đọc [Kiến trúc tổng thể](/help/architecture) trước để quen tên các miền.

> Muốn đọc tới **từng file, từng hàm, từng annotation** thì sang [Mã nguồn: từng file, từng dòng](ma-nguon/ban-do.md). Phải sửa hay nuôi dự án thì mở [Sổ tay bảo trì](ma-nguon/bao-tri.md).

## 1. Cần biết gì trước

| Cần | Mức nào | Chưa biết thì |
|---|---|---|
| Java | Đọc được class, interface, `List`, `Map`, biểu thức `x -> …` | Học trước, đây là nền |
| Spring Boot | Biết `@Service`, `@RestController` là gì | Mục 3 có giải thích đủ để bắt đầu |
| SQL | `select`, `insert`, khóa chính | Đủ để đọc các bảng |
| JavaScript, React | Chỉ cần khi sửa giao diện | Bỏ qua nếu chỉ làm máy chủ |
| Đồ thị | Không cần biết trước | Đọc mục 1 và 2 của Kiến trúc tổng thể |

Trong mã có dùng `record`. Đó là cách viết ngắn của một lớp chỉ để giữ dữ liệu, có sẵn hàm khởi tạo và các hàm đọc:

```java
public record Vertex(Object id, String label, Map<String, Object> properties) { }
```

## 2. Hai thư mục chính

```
graph-platform/
├── graph-server/          MÁY CHỦ, viết bằng Java
│   ├── pom.xml            danh sách thư viện và cách đóng gói (Maven)
│   ├── src/main/java/     mã chạy thật, 696 file, 65.000 dòng
│   ├── src/main/resources/
│   │   ├── application.properties        mọi cài đặt
│   │   ├── db/migration/                 các bảng SQL, từ V1 tới V14
│   │   └── samples/                      dữ liệu mẫu
│   ├── src/test/java/     kiểm thử, 109 file
│   └── data/              dữ liệu khi chạy, xóa đi là như mới cài
│
├── graph-ui/              GIAO DIỆN, viết bằng JavaScript và React
│   ├── src/               mã giao diện
│   ├── public/huong-dan/  hướng dẫn sử dụng và chính tài liệu này
│   └── build/             bản đã đóng gói để máy chủ đưa ra
│
├── README.md              cách chạy
└── docs/
    ├── README.md          bản đồ mã nguồn
    ├── THIET-KE.md        quyết định thiết kế và lý do
    ├── DAC-TA.md          từng miền, luật và API
    ├── COT-LOI.md         cách cất đỉnh và cạnh
    ├── KE-HOACH.md        tiến độ
    ├── THIET-KE-LICH-SU.md
    └── HOC-JAVA-SPRING-BOOT.md
```

Hai phần chỉ gặp nhau ở một chỗ: giao diện gọi máy chủ qua địa chỉ `/api/v1.3/…`. Sửa bên này không phải dịch lại bên kia, miễn là câu trả lời giữ nguyên khuôn.

## 3. Một tính năng gồm gì

Đây là mục quan trọng nhất. Hiểu một tính năng nhỏ thì những tính năng khác cũng cùng một khuôn. Lấy **Không gian** làm ví dụ, vì nó nhỏ mà có đủ mọi lớp.

![Từ màn hình tới Controller, Service, Repository rồi bảng SQL](hinh/ba-lop.svg)

### Lớp 1, màn hình

`graph-ui/src/pages/GraphSpace/EditLayer.js` là hộp nhập tên và mô tả. Bấm lưu thì nó gọi hàm này trong `graph-ui/src/api/admin/manage.js`:

```js
const addGraphSpace = (data, config) => {
    return request.post('/graphspaces', data, config);
};
```

### Lớp 2, Controller: nhận yêu cầu

`SpaceController.java`. Lớp này chỉ đổi JSON thành Java rồi nhờ Service làm. **Không có luật nào ở đây.**

```java
@RestController                          // Spring: lớp này nhận yêu cầu HTTP
@RequestMapping(ApiPaths.SPACES)         // địa chỉ /api/v1.3/graphspaces
class SpaceController {
    private final SpaceService spaces;   // Spring tự đưa vào khi khởi động

    @Audit("Tạo không gian")             // ghi vào nhật ký thao tác
    @Allow.SuperAdmin                    // chỉ quản trị hệ thống được gọi
    @PostMapping
    Object create(@RequestBody SpaceForm form) {
        return view(spaces.create(form.name(), form.nickname(),
                form.description(), form.maxGraphNumber()));
    }
}
```

Ba nhãn `@Audit`, `@Allow`, `@PostMapping` đọc là: *việc này tên gì, ai được làm, gọi bằng cách nào*. Thiếu nhãn `@Allow` thì kiểm thử báo lỗi, nên không thể quên phân quyền.

### Lớp 3, Service: luật nghiệp vụ

`SpaceService.java`. Mọi quyết định nằm ở đây.

```java
@Transactional                          // hỏng ở đâu thì trả lại như cũ
public Space create(String name, …) {
    // Luật: tên chỉ gồm chữ thường không dấu, số và gạch dưới
    Names.code("không gian", name);
    // Luật: không trùng tên
    if (spaces.findByName(name).isPresent()) {
        throw conflict("Đã có không gian '%s'", name);
    }
    // Nhờ miền auth tạo sẵn hai vai trò
    roles.spaceCreated(name);
    // Cất xuống bảng
    return spaces.save(new Space(null, name, …));
}
```

`@Transactional` là chỗ đáng nhớ: nếu dòng cuối hỏng thì hai vai trò vừa tạo ở dòng trên cũng bị gỡ đi. Không bao giờ có vai trò của một không gian không tồn tại.

### Lớp 4, Repository: đọc ghi bảng

`SpaceRepository.java`. Đây **chỉ là một interface**. Spring Data nhìn tên hàm rồi tự viết câu SQL:

```java
public interface SpaceRepository extends ListCrudRepository<Space, Long> {
    // Spring hiểu: select * from space where name = ?
    Optional<Space> findByName(String name);
}
```

### Lớp 5, bảng SQL

Bảng được tạo bằng file trong `db/migration`. Công cụ Flyway chạy những file chưa chạy, theo thứ tự số:

```sql
create table space (
    id          bigint generated by default as identity primary key,
    name        varchar(48)  not null unique,
    nickname    varchar(48)  not null,
    description varchar(500) not null,
    max_graphs  int          not null,
    created_at  timestamp    not null
);
```

File đã phát hành thì không sửa. Muốn đổi bảng thì viết file mới, số kế tiếp.

### Vì sao phải chia lớp

| Nếu gộp hết vào Controller | Chia lớp thì |
|---|---|
| Muốn tạo không gian từ chỗ khác, ví dụ việc chạy nền, phải chép lại mã | Gọi `SpaceService.create` |
| Kiểm thử luật phải giả làm trình duyệt | Gọi thẳng hàm của Service |
| Đổi cách cất dữ liệu phải sửa khắp nơi | Chỉ sửa Repository |

**Ngoại lệ:** đỉnh và cạnh không nằm trong SQL nên `graphdata` không có Repository. Chỗ đó thay bằng `store`, phần nói chuyện với RocksDB.

## 4. Mười lăm thư mục của máy chủ

Tất cả nằm ở `graph-server/src/main/java/vn/graphplatform/`. Mỗi miền một thư mục, cùng tên với miền.

| Thư mục | Số file | Mở ra khi muốn sửa | Lớp nên đọc đầu tiên |
|---|---|---|---|
| `auth` | 55 | Đăng nhập, tài khoản, vai trò, token | `web/LoginController` |
| `catalog` | 35 | Tạo, chép, xóa đồ thị và không gian | `application/SpaceService` |
| `schema` | 53 | Luật khai báo loại, thuộc tính, chỉ mục | `domain/SchemaDraft` |
| `graphdata` | 87 | Thêm, sửa, xóa, tìm đỉnh và cạnh | `api/GraphDataService` |
| `query` | 118 | Gremlin, Cypher, ô tìm kiếm | `application/QueryService` |
| `algorithm` | 66 | Thuật toán | `olap/centrality/PageRank` |
| `ingest` | 66 | Nhập, xuất, gửi thay đổi ra Kafka | `load/Importer` |
| `ai` | 65 | Hỏi đáp, tài liệu, dựng đồ thị từ văn bản | `answer/application/AnswerService` |
| `task` | 16 | Hàng đợi việc nền | `application/TaskRunner` |
| `operations` | 31 | Theo dõi, sao lưu, nhật ký | `backup/application/BackupService` |
| `store` | 28 | Cách đọc ghi RocksDB. Rất dễ hỏng dữ liệu, sửa cẩn thận | `engine/GraphStore` |
| `execution` | 18 | Giới hạn thời gian, chia việc cho nhiều nhân | `api/ExecutionService` |
| `cluster` | 24 | Nhiều máy chủ | `raft/RaftNode` |
| `web` | 16 | Khuôn câu trả lời, cách báo lỗi | `api/Envelope` |
| `shared` | 17 | Kiểu dùng chung | `error/DomainException` |

**Mẹo:** trong mỗi thư mục, mở `package-info.java` trước. File đó nói miền này lo gì, mỗi thư mục con làm gì, được gọi những miền nào, và một việc tiêu biểu đi qua những lớp nào theo đúng thứ tự.

## 5. Bên trong một miền

Mỗi miền giống một văn phòng: có quầy tiếp khách và có phòng làm việc. **Miền nào cũng chia đúng một kiểu**, nên quen một miền là tìm được đường trong những miền còn lại.

![Phần công khai gồm api, model, event; phần riêng gồm web, application, domain, persistence](hinh/ben-trong-mien.svg)

| Thư mục | Chứa gì | Miền khác dùng được |
|---|---|---|
| `api` | Các interface: "nhờ tôi được những việc này". Không phải địa chỉ REST | Có |
| `model` | Kiểu dữ liệu trao qua lại, như `Vertex`, `Graph` | Có |
| `event` | Tin báo "vừa có việc này", như `GraphDeleted` | Có |
| `web` | Controller | Không |
| `application` | Service: mở giao dịch, điều phối | Không |
| `domain` | Luật nghiệp vụ, chỉ là Java, không biết tới Spring hay SQL | Không |
| `persistence` | Repository: đọc ghi bảng SQL | Không |
| `integration` | Chỗ nói chuyện với thư viện hoặc dịch vụ bên ngoài | Không |

Muốn tìm một lớp thì hỏi nó làm việc gì:

| Lớp làm việc này | Nằm ở | Ví dụ trong `catalog` |
|---|---|---|
| Nhận yêu cầu HTTP | `web` | `SpaceController` |
| Mở giao dịch, gọi các bên theo thứ tự | `application` | `SpaceService` |
| Giữ luật và dữ liệu của riêng miền | `domain` | `Space` |
| Đọc ghi bảng SQL | `persistence` | `SpaceRepository` |

Có hai chỗ khác đi, và chỉ hai chỗ này:

- **Ba miền `ai`, `ingest` và `operations` chia theo chức năng trước**, vì mỗi miền gồm nhiều việc không dính tới nhau. Bên trong mỗi chức năng lại là đúng bộ thư mục trên, như `ingest/job/web`, `operations/backup/application`.
- **Phần bộ máy chia theo bước xử lý.** Chạy một câu Cypher hay tính PageRank không phải là "nhận yêu cầu, kiểm tra, lưu bảng", nên thư mục mang tên bước: `query/cypher` có `syntax` (đọc chữ), `check` (soát nghĩa), `plan` (chọn cách làm), `eval` (tính biểu thức)… Những miền có bộ máy là `graphdata`, `query`, `algorithm`; `store` thì cả miền là bộ máy.

## 6. Miền này gọi miền kia thế nào

### Luật: chỉ gọi xuống

![Mười hai thư mục xếp từ trên xuống, dòng trên được gọi dòng dưới](hinh/thu-tu-goi.svg)

Ví dụ truy vấn cần đọc đỉnh nên `query` gọi `graphdata`. Ngược lại, `graphdata` không được biết là có ai đang truy vấn nó.

Vì sao phải có luật này? Nếu A gọi B và B gọi lại A, thì không thể hiểu, kiểm thử hay sửa riêng một bên. Có thứ tự thì đọc từ dưới lên, lúc nào cũng chỉ cần biết những dòng bên dưới.

### Cách 1: gọi thẳng, khi cần câu trả lời ngay

```java
// Trong miền query, cần biết đồ thị
private final GraphCatalog graphs;          // interface ở catalog/api
Graph graph = graphs.get(space, name);
```

`query` chỉ thấy interface `GraphCatalog`. Lớp làm thật là `GraphService` nằm trong phần riêng của `catalog`.

### Cách 2: phát sự kiện, khi miền dưới cần miền trên làm gì đó

Xóa một đồ thị thì phải dừng việc nền, tắt lịch nhập, bỏ tài liệu AI của nó. Nhưng `catalog` nằm dưới các miền đó, không được gọi lên. Cách giải: báo một tin, ai quan tâm thì nghe.

```java
// catalog/application/GraphService.java: chỉ báo tin, không biết ai nghe
events.publishEvent(new GraphDeleted(current));

// task/application/TaskService.java: nghe và làm phần của mình
@EventListener
void onGraphDeleted(GraphDeleted event) {
    tasks.deleteByGraph(event.graph().id());
}
```

Thêm một miền mới cần dọn dẹp thì chỉ viết thêm chỗ nghe, không sửa `catalog`.

Tên hàm nghe cho biết nó chạy lúc nào. `on…` chạy ngay trong giao dịch của bên báo tin: hàm này hỏng thì cả việc xóa cũng bị hủy. `after…` chỉ chạy khi giao dịch đó đã xong hẳn.

### Cách 3: miền dưới chừa sẵn chỗ cắm

`task` chạy việc nền nhưng không biết từng loại việc là gì. Nó khai báo interface `TaskHandler`; miền nào có việc thì viết một lớp thực hiện interface đó, như `AlgorithmTask`, `ImportRunner`. Tên của cách này là *Dependency Inversion*.

## 7. Ai canh những luật này

Luật chỉ viết trong tài liệu thì vài tháng là bị quên. Ở đây máy canh. File `architecture/ModuleTest.java` đọc toàn bộ mã mỗi lần chạy kiểm thử:

| Mã luật | Báo lỗi khi |
|---|---|
| CHU-2 | Gọi một miền chưa khai báo, hoặc đụng vào phần riêng của miền khác |
| CHU-7 | Các thư mục gọi vòng lẫn nhau |
| CHU-8 | Một thư mục có quá 15 file |
| CHU-11 | `api`, `model`, `event` gọi vào phần làm thật |
| CHU-12 | Controller đụng thẳng vào bảng SQL hoặc RocksDB, hoặc nhờ một controller khác |
| CHU-13 | Luật trong `domain` dùng tới Spring, HTTP hay SQL |
| CHU-16 | Một miền có thư mục ngoài bộ thư mục chung |
| CHU-17 | Lớp nằm sai chỗ, ví dụ Controller ở ngoài `web`, dữ liệu ở `api` thay vì `model` |
| CHU-18 | Controller đưa cả một đoạn mã (lambda) xuống Service thay vì gọi một hàm có tên |
| CHU-20 | Hàm nghe sự kiện không đặt tên theo sự kiện nó nghe |

Còn cách trình bày thì hai công cụ khác canh: Spotless xếp lại mã theo đúng một kiểu, Checkstyle chặn dòng quá 120 cột, `if` không có ngoặc nhọn, điều kiện `? :` lồng nhau.

Các mã như `CHU-2`, `GRA-1`, `QRY-14` là số hiệu của luật trong `docs/DAC-TA.md`. Kiểm thử của luật nào thì mang mã đó trong tên, nên tìm mã là ra cả luật lẫn chỗ kiểm chứng.

## 8. Giao diện

![App và routes, Shell, pages, modules, components, visualization, api](hinh/giao-dien.svg)

Mã nằm ở `graph-ui/src/`.

| Thư mục | Chứa gì | Mở ra khi muốn |
|---|---|---|
| `routes` | Địa chỉ nào mở trang nào | Thêm một trang |
| `pages` | Mỗi khu việc một thư mục: `Explore`, `Ingest`, `Ai`, `Schema`, `Operations`… | Sửa một trang |
| `modules` | Ba màn hình lớn: truy vấn, thuật toán, tác vụ; và các nút trên hình vẽ | Sửa trang Truy vấn |
| `components` | Mảnh dùng lại nhiều nơi: `PageHeader`, `GraphSelect`, `LoadFailed` | Tìm xem đã có sẵn chưa |
| `components/Shell` | Khung trang: thanh trên, danh mục bên trái | Sửa menu |
| `visualization` | Vẽ đồ thị 2D, viết bằng TypeScript | Đổi cách vẽ đỉnh, cạnh |
| `api` | Mọi lời gọi tới máy chủ | Gọi thêm một địa chỉ |
| `i18n` | Chữ trên màn hình, tiếng Việt và tiếng Anh | Sửa một câu chữ |
| `styles` | Màu, cỡ chữ, khoảng cách dùng chung | Đổi màu |

Hai quy ước:

- **Trang không gọi thẳng máy chủ.** Trang gọi hàm trong `api`, hàm đó mới gọi. Nhờ vậy lỗi mạng, hết phiên đăng nhập được xử lý ở một chỗ.
- **Không viết chữ tiếng Việt thẳng trong trang.** Viết `t('help.guide')`, còn câu chữ nằm trong `i18n`.

Phần giao diện lấy từ Hubble của Apache HugeGraph rồi sửa dần. File nào lấy từ đó thì đầu file có dòng ghi giấy phép của Apache, phải giữ nguyên. File không có dòng đó là do dự án tự viết.

## 9. Muốn sửa thì mở đâu

| Muốn | Mở |
|---|---|
| Đổi chữ trên màn hình | `graph-ui/src/i18n/resources/vi-VN` |
| Đổi màu chung | `graph-ui/src/styles/workbench.scss`, `theme.ts` |
| Đổi giới hạn 30 giây của câu truy vấn | `application.properties`, dòng `graph.query.direct.time` |
| Thêm một hàm cho Cypher | `query/cypher/eval/Functions.java` |
| Sửa cách Cypher chọn thứ tự làm | `query/cypher/plan/Planner.java` |
| Thêm một thuật toán | `algorithm/olap`, xem `olap/centrality/PageRank.java` làm mẫu |
| Đọc thêm một loại nguồn dữ liệu | `ingest/connector`, viết một lớp thực hiện interface `Source` |
| Thêm một dịch vụ AI | `ai/gateway/integration/ModelFactory.java` |
| Sửa lời dặn cho AI | Trang **Quản trị → Mô hình AI**, hoặc `src/main/resources/ai` |
| Thêm cột vào một bảng SQL | File mới trong `db/migration`, rồi thêm trường vào `record` của bảng đó |
| Đổi cách báo lỗi | `web/api/ErrorStatus.java`, `web/config/ApiErrors.java` |

## 10. Thêm một tính năng, từng bước

Giả sử cần thêm *ghi chú cho không gian*.

1. **Viết luật trước.** Ghi vào `docs/DAC-TA.md`: ghi chú dài tối đa bao nhiêu, ai được sửa.
2. **Thêm cột.** Tạo `V15__ghi_chu_khong_gian.sql` trong `db/migration`.
3. **Thêm trường** vào `record Space` trong `catalog/domain`.
4. **Thêm luật** vào `SpaceService`, dùng `throw bad("…")` khi sai. Câu lỗi viết bằng tiếng Việt, nói rõ sai gì và làm gì tiếp.
5. **Mở ra ngoài** ở `SpaceController`: chọn `@Allow.…`, đặt tên việc ở `@Audit("…")`.
6. **Viết kiểm thử** cho luật, tên mang mã luật. Chạy trên SQL và RocksDB thật, không giả lập.
7. **Làm giao diện**: thêm hàm ở `api`, ô nhập ở `pages/GraphSpace`, chữ ở `i18n`.
8. **Chạy tất cả kiểm thử** bằng `mvn verify`, rồi mở trình duyệt bấm thử.

Khi không chắc tính năng thuộc miền nào, hỏi: *dữ liệu này của ai?* Nó thuộc miền đang giữ dữ liệu đó. Chỉ tạo miền mới khi có cả dữ liệu riêng lẫn luật riêng.

## 11. Kiểm thử

| Loại | Ở đâu | Kiểm gì |
|---|---|---|
| Từng miền | `graph-server/src/test/java`, cùng tên thư mục với mã | Luật nghiệp vụ, trên RocksDB và H2 thật |
| Ngẫu nhiên | `RandomOperationsTest`, `GlobalAlgorithmsTest` | Hàng nghìn thao tác hoặc đồ thị sinh ngẫu nhiên, so với cách tính đơn giản mà chắc đúng |
| Quyền | `PermissionTest` | Mỗi địa chỉ API gọi bằng từng loại người |
| Kiến trúc | `ModuleTest` | Mục 7 |
| Giao diện | File `*.test.js` nằm cạnh file được kiểm | Trang hiện đúng, bấm nút gọi đúng |

```powershell
cd graph-server
mvn test          # chỉ kiểm thử
mvn verify        # thêm soát mã, đo độ phủ, tìm lỗ hổng hay gặp
```

`mvn verify` dừng lại nếu trình biên dịch có cảnh báo, kiểm thử đi qua chưa tới 88% số dòng, hoặc công cụ soát mã thấy lỗi.

## 12. Đọc mã theo thứ tự nào

Đừng đọc từ file đầu tới file cuối. Đi theo năm chặng, mỗi chặng chừng một, hai buổi:

| Chặng | Đọc | Để hiểu |
|---|---|---|
| 1 | `catalog`: `web/SpaceController`, `application/SpaceService`, `persistence/SpaceRepository` | Khuôn Controller, Service, Repository |
| 2 | `schema/domain/SchemaDraft`, `schema/application/SchemaService` | Luật tách khỏi SQL thế nào |
| 3 | `store/model/Table`, `store/engine/GraphStore`, rồi `graphdata/storage/ElementCodec` | Đỉnh và cạnh thành byte ra sao |
| 4 | `query/cypher`: `syntax/Token`, `syntax/CypherParser`, `plan/Planner`, `run/Interpreter` | Tự viết một ngôn ngữ truy vấn |
| 5 | `algorithm/olap/centrality/PageRank`, `execution/session/ParallelExecutor` | Tính trên cả đồ thị, chia việc cho nhiều nhân |

Mỗi chặng nên mở kiểm thử đi kèm trước. Kiểm thử là ví dụ ngắn nhất về cách dùng một lớp, và chạy từng dòng trong IDE được.

## 13. Tên gọi chính thức

Dùng khi trình bày hoặc tìm đọc thêm. Bên trái là cách nói dễ hiểu đã dùng ở trên.

| Trong tài liệu này | Tên chính thức |
|---|---|
| Nguyên khối chia miền | Modular Monolith |
| Miền | Bounded Context, trong Domain-Driven Design |
| Mỗi miền một thư mục | Package by Feature |
| Controller, Service, Repository | Layered Architecture |
| Quầy tiếp khách `api`, `model`, `event` | Published Interface; Spring Modulith gọi là Named Interface |
| Phát tin "vừa có việc này" | Domain Event |
| Chừa sẵn chỗ cắm | Dependency Inversion |
| Giữ dòng trước rồi mới sửa | Pessimistic Lock |
| Cất tin cùng giao dịch rồi gửi sau | Transactional Outbox |
| Chọn cách làm đọc ít nhất | Cost-Based Optimizer |
| Chia một câu cho nhiều nhân | Morsel-Driven Parallelism |
| Nhật ký chung của nhiều máy | Raft, Replicated State Machine |

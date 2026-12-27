# Luật và bảng SQL

Thuộc module [`catalog`](../catalog.md).

Trang này có 7 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`Space.java`](#spacejava) | Dòng của bảng SQL | Nhóm nhiều đồ thị. |
| [`SpaceRepository.java`](#spacerepositoryjava) | Repository | Các không gian đồ thị. |
| [`GraphRepository.java`](#graphrepositoryjava) | Repository | Các đồ thị đang có. |
| [`GraphVariable.java`](#graphvariablejava) | Dòng của bảng SQL | Biến của đồ thị là ghi chú gắn vào **cả đồ thị**, không phải vào một đỉnh. |
| [`GraphVariableRepository.java`](#graphvariablerepositoryjava) | Repository | Các biến có tên mà người dùng lưu kèm một đồ thị. |
| [`UnusedStore.java`](#unusedstorejava) | Dòng của bảng SQL | Kho không còn đồ thị nào dùng, chờ xóa thư mục. |
| [`UnusedStoreRepository.java`](#unusedstorerepositoryjava) | Repository | Các kho dữ liệu không còn đồ thị nào dùng, chờ được xóa khỏi ổ đĩa. |

## `Space.java`

*Dòng của bảng SQL, 12 dòng, `catalog/domain/Space.java`.*

Nhóm nhiều đồ thị.

Một không gian là một nhóm đồ thị, thường ứng với một phòng ban hay một dự án. Quyền cũng cấp theo không gian.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 8
@Table
public record Space(
        @Id Long id, String name, String nickname, String description, int maxGraphs, LocalDateTime createdAt) {
    public static final String DEFAULT = "DEFAULT";
}
```

- **Dòng 8.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `space`.
- **Dòng 9.** `public record Space(`: Từng trường là từng cột của bảng `space`. `Long id` viết hoa vì có thể null (chưa lưu). `int maxGraphs` viết thường vì luôn phải có. Spring Data tự nối `maxGraphs` với cột `max_graphs`. `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.
- **Dòng 10.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.
- **Dòng 11.** `DEFAULT = "DEFAULT"`: Tên của không gian luôn có sẵn. Để thành hằng số cho mọi nơi dùng chung, gõ sai tên hằng là trình biên dịch báo ngay.

## `SpaceRepository.java`

*Repository, 18 dòng, `catalog/persistence/SpaceRepository.java`.*

Các không gian đồ thị.

Đây là **toàn bộ** phần SQL của không gian. Không có lớp nào thực hiện interface này: lúc khởi động, Spring Data tự sinh ra một lớp.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Space`](#spacejava).

### Khai báo

```java 10
public interface SpaceRepository extends ListCrudRepository<Space, Long> {
    Optional<Space> findByName(String name);

    List<Space> findAllByOrderById();

    /** Đọc và giữ dòng này đến hết giao dịch, để hai người cùng tạo đồ thị không vượt được giới hạn. */
    @Query("select * from space where name = :name for update")
    Optional<Space> lock(String name);
}
```

- **Dòng 10.** `extends`: `ListCrudRepository<Space, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 11.** `findByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from space where name = :name`. Ai gọi: [`GraphService.checkSpace`](dich-vu.md#graphservicecheckspace), [`SpaceService.onLeadershipTaken`](dich-vu.md#spaceserviceonleadershiptaken), [`SpaceService.get`](dich-vu.md#spaceserviceget), [`SpaceService.create`](dich-vu.md#spaceservicecreate).
- **Dòng 13.** `findAllByOrderById`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from space order by id`. Ai gọi: [`SpaceService.mine`](dich-vu.md#spaceservicemine).
- **Dòng 16.** `@Query("select * from space where name = :name for update")`: Ba chữ `for update` là khóa. Hai giao dịch cùng gọi thì cái sau đứng chờ tới khi cái trước chốt hoặc hủy. Kiểu khóa này gọi là *pessimistic locking*: cứ cho là sẽ có tranh chấp nên giữ trước. Chỉ có nghĩa khi đang ở trong một `@Transactional`, ngoài giao dịch thì vừa giữ đã nhả. [`@Query`](../annotation.md#query) `for update` giữ dòng đọc được cho riêng giao dịch này, ai đến sau phải chờ. `:name` lấy từ tham số cùng tên.
- **Dòng 17.** `lock`. Ai gọi: [`GraphService.makeDefault`](dich-vu.md#graphservicemakedefault), [`GraphService.add`](dich-vu.md#graphserviceadd), [`SpaceService.update`](dich-vu.md#spaceserviceupdate), [`SpaceService.delete`](dich-vu.md#spaceservicedelete).

## `GraphRepository.java`

*Repository, 24 dòng, `catalog/persistence/GraphRepository.java`.*

Các đồ thị đang có. Bảng này chỉ ghi thông tin về đồ thị, còn đỉnh và cạnh nằm trong kho RocksDB.

Đọc ghi bảng `graph`. `nextVersion` vừa tăng số phiên bản vừa giữ dòng đó tới hết giao dịch: ai muốn đổi cùng đồ thị phải chờ. Cả hệ thống dựa vào câu SQL một dòng này để hai người không cùng đổi một đồ thị.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`Graph`](hop-dong.md#graphjava).

### Khai báo

```java 11
public interface GraphRepository extends ListCrudRepository<Graph, Long> {
    Optional<Graph> findBySpaceAndName(String space, String name);

    List<Graph> findBySpaceOrderByName(String space);

    int countBySpace(String space);

    List<Graph> findByChangesNot(Graph.Changes changes);

    /** Tăng phiên bản, đồng thời giữ dòng này đến hết giao dịch: ai muốn đổi cùng đồ thị thì phải chờ. */
    @Modifying
    @Query("update graph set version = version + 1 where id = :id")
    int nextVersion(long id);
}
```

- **Dòng 11.** `extends`: `ListCrudRepository<Graph, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `findBySpaceAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from graph where space = :space and name = :name`. Ai gọi: [`GraphService.get`](dich-vu.md#graphserviceget), [`GraphService.add`](dich-vu.md#graphserviceadd).
- **Dòng 14.** `findBySpaceOrderByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from graph where space = :space order by name`. Ai gọi: [`GraphService.list`](dich-vu.md#graphservicelist), [`GraphService.makeDefault`](dich-vu.md#graphservicemakedefault).
- **Dòng 16.** `countBySpace`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select count(*) from graph where space = :space`. Ai gọi: [`GraphService.count`](dich-vu.md#graphservicecount), [`GraphService.add`](dich-vu.md#graphserviceadd).
- **Dòng 18.** `findByChangesNot`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from graph where changes <> :changes`. Ai gọi: [`GraphService.sending`](dich-vu.md#graphservicesending).
- **Dòng 21.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc. Giá trị trả về là số dòng đã đổi.
- **Dòng 22.** Một câu làm hai việc. Nó tăng số phiên bản, và như mọi câu `update` khác, nó giữ khóa dòng đó tới khi giao dịch kết thúc. Viết `version = version + 1` để SQL tự cộng: đọc ra Java rồi ghi lại thì hai người cùng lúc sẽ mất một lần tăng. [`@Query`](../annotation.md#query) `:id` lấy từ tham số cùng tên.
- **Dòng 23.** `nextVersion`. Ai gọi: [`GraphService.nextVersion`](dich-vu.md#graphservicenextversion).

## `GraphVariable.java`

*Dòng của bảng SQL, 8 dòng, `catalog/domain/GraphVariable.java`.*

Biến của đồ thị là ghi chú gắn vào **cả đồ thị**, không phải vào một đỉnh. Ví dụ:

```json
{"nguon_du_lieu": "Phòng kế toán", "nam_du_lieu": 2026, "da_kiem_tra": true}
```

Trong bảng `graph_variable`, mỗi biến một dòng:

| id | graph_id | name | content |
|---|---|---|---|
| 1 | 42 | nguon_du_lieu | `"Phòng kế toán"` |
| 2 | 42 | nam_du_lieu | `2026` |
| 3 | 42 | da_kiem_tra | `true` |

- `content`: giá trị, dạng JSON

### Khai báo

```java 7
@Table
public record GraphVariable(@Id Long id, long graphId, String name, String content) {}
```

- **Dòng 7.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `graph_variable`.
- **Dòng 8.** `public record GraphVariable(`: `Long id` viết hoa vì lúc chưa lưu thì là null, SQL sẽ cấp. `long graphId` viết thường vì luôn phải có. `String content` chứa JSON: chữ thì có cả dấu ngoặc kép, số thì không. Nhờ lưu dạng JSON mà một cột chứa được mọi kiểu. [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `GraphVariableRepository.java`

*Repository, 21 dòng, `catalog/persistence/GraphVariableRepository.java`.*

Các biến có tên mà người dùng lưu kèm một đồ thị.

Đọc ghi bảng `graph_variable`.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Optional` (có thể có, có thể không, thay cho trả về null).
- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`GraphVariable`](#graphvariablejava).

### Khai báo

```java 11
public interface GraphVariableRepository extends ListCrudRepository<GraphVariable, Long> {
    List<GraphVariable> findByGraphIdOrderByName(long graphId);

    Optional<GraphVariable> findByGraphIdAndName(long graphId, String name);

    int countByGraphId(long graphId);

    @Modifying
    @Query("delete from graph_variable where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
```

- **Dòng 11.** `extends`: `ListCrudRepository<GraphVariable, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).
- **Dòng 12.** `findByGraphIdOrderByName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from graph_variable where graph_id = :graphId order by name`. Ai gọi: [`GraphVariableService.all`](dich-vu.md#graphvariableserviceall), [`GraphVariableService.onGraphCloned`](dich-vu.md#graphvariableserviceongraphcloned).
- **Dòng 14.** `findByGraphIdAndName`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select * from graph_variable where graph_id = :graphId and name = :name`. Ai gọi: [`GraphVariableService.put`](dich-vu.md#graphvariableserviceput), [`GraphVariableService.find`](dich-vu.md#graphvariableservicefind).
- **Dòng 16.** `countByGraphId`. Không viết SQL: Spring Data đọc tên hàm rồi tự viết `select count(*) from graph_variable where graph_id = :graphId`. Ai gọi: [`GraphVariableService.put`](dich-vu.md#graphvariableserviceput).
- **Dòng 18.** [`@Modifying`](../annotation.md#modifying) Câu này đổi dữ liệu chứ không đọc.
- **Dòng 19.** [`@Query`](../annotation.md#query) `:graphId` lấy từ tham số cùng tên.
- **Dòng 20.** `deleteByGraph`. Ai gọi: [`GraphVariableService.replace`](dich-vu.md#graphvariableservicereplace), [`GraphVariableService.onGraphDeleted`](dich-vu.md#graphvariableserviceongraphdeleted).

## `UnusedStore.java`

*Dòng của bảng SQL, 8 dòng, `catalog/domain/UnusedStore.java`.*

Kho không còn đồ thị nào dùng, chờ xóa thư mục.

### Khai báo

```java 7
@Table
public record UnusedStore(@Id Long id, String store) {}
```

- **Dòng 7.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `unused_store`.
- **Dòng 8.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

## `UnusedStoreRepository.java`

*Repository, 7 dòng, `catalog/persistence/UnusedStoreRepository.java`.*

Các kho dữ liệu không còn đồ thị nào dùng, chờ được xóa khỏi ổ đĩa.

Interface rỗng mà vẫn đủ dùng: `save`, `findAll`, `deleteById` có sẵn từ [ListCrudRepository](../thu-vien.md#spring-data).

**Mượn từ thư viện**

- Spring Data: `ListCrudRepository` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

**Dùng của dự án:** [`UnusedStore`](#unusedstorejava).

### Khai báo

```java 7
public interface UnusedStoreRepository extends ListCrudRepository<UnusedStore, Long> {}
```

- **Dòng 7.** `extends`: `ListCrudRepository<UnusedStore, Long>` (có sẵn `save`, `findById`, `findAll`, `deleteById`…).

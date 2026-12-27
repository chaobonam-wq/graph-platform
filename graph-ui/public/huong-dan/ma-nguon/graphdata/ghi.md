# Ghi

Thuộc module [`graphdata`](../graphdata.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`EdgeWriter.java`](#edgewriterjava) | Lớp | Thêm, sửa, gộp, xóa cạnh. |
| [`ElementLocks.java`](#elementlocksjava) | Lớp | Giữ một đỉnh hoặc cạnh tới hết giao dịch rồi đọc nó, nên nội dung đọc được là mới nhất và không ai khác sửa được. |
| [`ElementRowWriter.java`](#elementrowwriterjava) | Lớp | Ghi xuống kho: đổi các dòng của bản cũ thành các dòng của bản mới, ở mọi bảng cùng lúc. |
| [`EndpointValidator.java`](#endpointvalidatorjava) | Lớp | Hai đầu của một cạnh phải có sẵn và đúng loại. |
| [`ExpirationPolicy.java`](#expirationpolicyjava) | Lớp | Một đỉnh hoặc cạnh sống tới lúc nào. |
| [`PropertyMerger.java`](#propertymergerjava) | Lớp | Gộp giá trị mới với giá trị đang có: theo khai báo của thuộc tính (cộng dồn, lấy lớn nhất…), hoặc theo cách người gọi yêu cầu. |
| [`PropertyValidator.java`](#propertyvalidatorjava) | Lớp | Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không. |
| [`VertexWriter.java`](#vertexwriterjava) | Lớp | Thêm, sửa, gộp, xóa đỉnh. |
| [`WriteContext.java`](#writecontextjava) | Record | Những gì mọi phần của một giao dịch ghi dùng chung. |
| [`WritePermissions.java`](#writepermissionsjava) | Lớp | Người đang ghi được thêm, sửa, xóa loại nào. |

## `EdgeWriter.java`

*Lớp, 141 dòng, `graphdata/write/EdgeWriter.java`.*

Thêm, sửa, gộp, xóa cạnh.

Cùng dáng với [`VertexWriter`](#vertexwriterjava), thêm việc kiểm hai đầu.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).
- Hàm truyền như giá trị: `Function` (một vào, một ra).

**Dùng của dự án:** [`Edge`](kieu.md#edgejava), [`EdgeId`](kieu.md#edgeidjava), [`Ids`](kieu.md#idsjava), [`IfExists`](kieu.md#ifexistsjava), [`Merge`](kieu.md#mergejava), [`ElementVisibility`](doc.md#elementvisibilityjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 21
public final class EdgeWriter {
    private final WriteContext context;
    private final Schema schema;
    private final ElementVisibility visibility;
```

- **Dòng 22.** `context`: [`WriteContext`](#writecontextjava). Những gì mọi phần của một giao dịch ghi dùng chung. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 23.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 24.** `visibility`: [`ElementVisibility`](doc.md#elementvisibilityjava). Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì.

### `EdgeWriter (tạo)`

*Ai gọi: [`WriteSession`](phien.md#writesession-tạo).*

```java 26
public EdgeWriter(WriteContext context) {
    this.context = context;
    this.schema = context.read().schema();
    this.visibility = context.read().visibility();
}
```

- **Dòng 27.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `EdgeWriter.add`

*Ai gọi: [`WriteSession.addEdge`](phien.md#writesessionaddedge-2), [`EdgeWriter.merge`](#edgewritermerge).*

```java 32
public Edge add(String labelName, Object source, Object target, Map<String, ?> values, IfExists rule) {
    EdgeLabel label = concrete(labelName);
    context.permissions().write(label, values);
    Map<String, Object> properties = context.properties().combine(label, Map.of(), values);
    EdgeId id = id(label, source, target, properties::get);
    context.ends().require(label, id);
    StoredElement old = context.locks().edge(id);
    boolean exists = visibility.visible(old);
    if (exists && rule == IfExists.FAIL) {
        throw conflict("Đã có cạnh '%s'", id);
    }
    if (exists && rule == IfExists.KEEP) {
        return (Edge) visibility.show(old);
    }
    EdgeLabel whole = context.read().full().edgeLabel(label.id());
    return put(
            old,
            id,
            whole,
            exists ? context.merger().onto(old, properties) : context.fresh(label, whole, properties));
}
```

- **Dòng 35.** [`PropertyValidator.combine`](#propertyvalidatorcombine): Ghép `changes` vào `base`, kiểm tra kiểu và những thuộc tính bắt buộc. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.
- **Dòng 36.** `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.
- **Dòng 37.** `context.ends().require(label, id);`: Kiểm và giữ hai đầu **trước** khi giữ cạnh. Mọi nơi giữ theo cùng thứ tự thì khó khóa chéo.
- **Dòng 39.** [`ElementVisibility.visible`](doc.md#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.
- **Dòng 44.** [`ElementVisibility.show`](doc.md#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.
- **Dòng 51.** [`PropertyMerger.onto`](#propertymergeronto): Ghi đè lên `old`: thay mọi thuộc tính, trừ những thuộc tính khai báo là phải gộp và những thuộc tính người ghi không được xem. [`WriteContext.fresh`](#writecontextfresh): Thuộc tính đầy đủ của một đỉnh hoặc cạnh mới. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `EdgeWriter.id`

ID của cạnh nối hai đỉnh này, với giá trị của các khóa sắp xếp lấy từ `values`.

*Ai gọi: [`EdgeWriter.merge`](#edgewritermerge).*

```java 55
public EdgeId id(String labelName, Object source, Object target, Map<String, ?> values) {
    EdgeLabel label = concrete(labelName);
    return id(label, source, target, key -> Values.parse(label.property(key).orElseThrow(), values.get(key)));
}
```

- **Dòng 57.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống. `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

### `EdgeWriter.concrete`

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`EdgeWriter.id`](#edgewriterid).*

```java 60
private EdgeLabel concrete(String name) {
    EdgeLabel label = schema.edgeLabel(name);
    check(label.edgelabelType() != EdgeLabel.Type.PARENT, "'%s' là loại cha, hãy chọn một loại con", name);
    return label;
}
```

- **Dòng 62.** `"'%s' là loại cha, hãy chọn một loại con"`: Loại cha như `giao_dich` chỉ để gom `chuyen_khoan` và `rut_tien`. Cạnh thật phải thuộc một loại con.

### `EdgeWriter.id (2)`

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`EdgeWriter.id`](#edgewriterid).*

```java 66
private EdgeId id(EdgeLabel label, Object source, Object target, Function<String, Object> sortKey) {
    return new EdgeId(
            Ids.parse(schema.vertexLabel(label.sourceLabel()), source),
            context.read().full().parentOf(label),
            label.id(),
            label.sortKeys().stream().map(sortKey).toList(),
            Ids.parse(schema.vertexLabel(label.targetLabel()), target));
}
```

- **Dòng 68.** [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.
- **Dòng 69.** [`Schema.parentOf`](../schema/kieu.md#schemaparentof): Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha.
- **Dòng 71.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `map` của `Stream`: đổi từng phần tử thành thứ khác. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

### `EdgeWriter.put`

- `old`: cạnh đang nằm ở ID này, null là chưa có

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`EdgeWriter.update`](#edgewriterupdate-2).*

```java 76
private Edge put(StoredElement old, EdgeId id, EdgeLabel label, Map<String, Object> properties) {
    Edge edge = new Edge(id, label.name(), label.sourceLabel(), label.targetLabel(), properties);
    StoredElement now = new StoredElement(edge, label, context.expiration().expiry(label, properties));
    context.rows().replace(old, now);
    return (Edge) visibility.show(now);
}
```

- **Dòng 78.** [`ExpirationPolicy.expiry`](#expirationpolicyexpiry): Thời hạn tính từ thuộc tính mốc, hoặc từ lần ghi này.
- **Dòng 79.** [`ElementRowWriter.replace`](#elementrowwriterreplace): Đổi các dòng của `old` thành các dòng của `now`.

### `EdgeWriter.update`

*Ai gọi: [`WriteSession.updateEdge`](phien.md#writesessionupdateedge).*

```java 83
public Edge update(EdgeId id, Map<String, ?> changes) {
    StoredElement old = context.locks().edge(id);
    if (!visibility.visible(old)) {
        throw missing("Không có cạnh '%s'", id);
    }
    return update(old, context.merger().aggregate(old, changes));
}
```

- **Dòng 88.** [`PropertyMerger.aggregate`](#propertymergeraggregate): Thuộc tính nào khai báo là phải gộp thì gộp giá trị mới với giá trị đang có.

### `EdgeWriter.update (2)`

*Ai gọi: [`EdgeWriter.update`](#edgewriterupdate), [`EdgeWriter.merge`](#edgewritermerge).*

```java 91
private Edge update(StoredElement old, Map<String, ?> changes) {
    context.permissions().write(old.label(), changes);
    return put(
            old,
            ((Edge) old.element()).id(),
            (EdgeLabel) old.label(),
            context.properties().change(old, changes));
}
```

- **Dòng 97.** [`PropertyValidator.change`](#propertyvalidatorchange): Thuộc tính của `old` sau khi sửa.

### `EdgeWriter.merge`

Có rồi thì chỉ đụng tới những thuộc tính nằm trong `values`.

*Ai gọi: [`WriteSession.mergeEdge`](phien.md#writesessionmergeedge).*

```java 101
public Edge merge(String labelName, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules) {
    EdgeLabel label = schema.edgeLabel(labelName);
    // Thiếu khóa sắp xếp thì để add báo lỗi.
    if (label.sortKeys().stream().anyMatch(key -> values.get(key) == null)) {
        return add(labelName, source, target, values, IfExists.REPLACE);
    }
    EdgeId id = id(labelName, source, target, values);
    StoredElement old = context.locks().edge(id);
    return visibility.visible(old)
            ? update(old, context.merger().merge(old, values, rules))
            : add(labelName, source, target, values, IfExists.REPLACE);
}
```

- **Dòng 104.** Không tính được ID thì đưa cho `add`, nó sẽ báo thiếu gì. Tránh viết cùng một câu lỗi ở hai nơi. `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.
- **Dòng 107.** [`EdgeWriter.id`](#edgewriterid): ID của cạnh nối hai đỉnh này, với giá trị của các khóa sắp xếp lấy từ `values`.
- **Dòng 110.** [`PropertyMerger.merge`](#propertymergermerge): Như `aggregate`, rồi gộp thêm theo `rules` của người gọi.

### `EdgeWriter.remove`

Trả về false nếu không có cạnh này, hoặc không được xem.

*Ai gọi: [`WriteSession.removeEdge`](phien.md#writesessionremoveedge).*

```java 115
public boolean remove(EdgeId id) {
    StoredElement old = context.locks().edge(id);
    if (old == null) {
        return false;
    }
    boolean alive = visibility.alive(old);
    if (alive && !visibility.readable(old.label())) {
        return false;
    }
    context.permissions().remove(old);
    context.rows().replace(old, null);
    return alive;
}
```

- **Dòng 120.** [`ElementVisibility.alive`](doc.md#elementvisibilityalive): Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn.
- **Dòng 124.** [`WritePermissions.remove`](#writepermissionsremove): Thứ đã hết hạn hoặc đang bị dọn thì ai cũng dọn hộ được.
- **Dòng 126.** `return alive;`: Dọn luôn cạnh đã hết hạn, nhưng trả về false vì với người dùng nó vốn không còn.

### `EdgeWriter.removeExpired`

Xóa cạnh ở khóa này của bảng OUT nếu nó đã hết hạn. Có thể vừa có người ghi lại nên phải xem lại sau khi giữ lock.

*Ai gọi: [`WriteSession.removeExpiredEdge`](phien.md#writesessionremoveexpirededge).*

```java 133
public boolean removeExpired(byte[] outKey) {
    StoredElement old = context.locks().edgeAt(outKey);
    if (old == null || !old.expired(visibility.now())) {
        return false;
    }
    context.rows().replace(old, null);
    return true;
}
```

## `ElementLocks.java`

*Lớp, 45 dòng, `graphdata/write/ElementLocks.java`.*

Giữ một đỉnh hoặc cạnh tới hết giao dịch rồi đọc nó, nên nội dung đọc được là mới nhất và không ai khác sửa được. Null là chưa có.

Quy tắc "giữ trước, đọc sau" gói vào một lớp. Tên kỹ thuật: *pessimistic locking* (khóa bi quan: cứ cho là sẽ có người giành).

**Dùng của dự án:** [`EdgeId`](kieu.md#edgeidjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Schema`](../schema/kieu.md#schemajava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 14
public final class ElementLocks {
    private final StoreTransaction tx;
    private final Schema full;

    ElementLocks(StoreTransaction tx, Schema full) {
        this.tx = tx;
        this.full = full;
    }
```

- **Dòng 15.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi.
- **Dòng 16.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `ElementLocks.vertex`

*Ai gọi: [`WriteSession.holdVertex`](phien.md#writesessionholdvertex), [`VertexWriter.add`](#vertexwriteradd), [`VertexWriter.merge`](#vertexwritermerge), [`VertexWriter.existing`](#vertexwriterexisting), [`VertexWriter.remove`](#vertexwriterremove), [`VertexWriter.removeEdgesBefore`](#vertexwriterremoveedgesbefore) và 1 chỗ khác.*

```java 23
public StoredElement vertex(Object id) {
    return vertexAt(ElementCodec.vertexKey(id));
}
```

### `ElementLocks.edge`

*Ai gọi: [`WriteSession.holdEdge`](phien.md#writesessionholdedge), [`EdgeWriter.add`](#edgewriteradd), [`EdgeWriter.update`](#edgewriterupdate), [`EdgeWriter.merge`](#edgewritermerge), [`EdgeWriter.remove`](#edgewriterremove).*

```java 27
public StoredElement edge(EdgeId id) {
    return edgeAt(ElementCodec.outKey(id));
}
```

### `ElementLocks.at`

*Ai gọi: [`ElementRowWriter.addToIndex`](#elementrowwriteraddtoindex), [`ElementRowWriter.removeDead`](#elementrowwriterremovedead).*

```java 31
StoredElement at(boolean edge, byte[] key) {
    return edge ? edgeAt(key) : vertexAt(key);
}
```

### `ElementLocks.vertexAt`

*Ai gọi: [`ElementLocks.vertex`](#elementlocksvertex), [`ElementLocks.at`](#elementlocksat).*

```java 35
StoredElement vertexAt(byte[] key) {
    byte[] content = tx.lock(Table.VERTEX, key);
    return content == null ? null : ElementCodec.vertex(full, key, content);
}
```

- **Dòng 36.** `byte[] content = tx.lock(Table.VERTEX, key);`: Giữ và đọc trong một bước. Trả về null là chưa có đỉnh, nhưng khóa vẫn được giữ, nên không ai khác tạo được nó trước ta.
- **Dòng 37.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.

### `ElementLocks.edgeAt`

- `outKey`: khóa ở bảng OUT

*Ai gọi: [`EdgeWriter.removeExpired`](#edgewriterremoveexpired), [`ElementLocks.edge`](#elementlocksedge), [`ElementLocks.at`](#elementlocksat), [`ElementRowWriter.removeEdge`](#elementrowwriterremoveedge).*

```java 41
StoredElement edgeAt(byte[] outKey) {
    byte[] content = tx.lock(Table.OUT, outKey);
    return content == null ? null : ElementCodec.edge(full, outKey, content, false);
}
```

- **Dòng 43.** [`ElementCodec.edge`](ma-hoa.md#elementcodecedge): Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`.

## `ElementRowWriter.java`

*Lớp, 158 dòng, `graphdata/write/ElementRowWriter.java`.*

Ghi xuống kho: đổi các dòng của bản cũ thành các dòng của bản mới, ở mọi bảng cùng lúc. Mọi thay đổi của đỉnh và cạnh đều đi qua đây, nên các bảng phụ, chỉ mục và danh sách thay đổi cần báo ra ngoài không thể lệch với dữ liệu chính.

Mọi thay đổi đều dồn về [`ElementRowWriter.replace`](#elementrowwriterreplace). Thêm là "cũ không có, mới có". Xóa là "cũ có, mới không". Sửa là cả hai.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Arrays` (việc với mảng: sắp, so sánh, chép), `List` (danh sách có thứ tự), `SortedMap` (bảng tra có thứ tự), `TreeMap` (bảng tra luôn sắp theo khóa).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`IndexMaintainer`](chi-muc.md#indexmaintainerjava), [`UniqueConstraintChecker`](chi-muc.md#uniqueconstraintcheckerjava), [`Edge`](kieu.md#edgejava), [`OlapProperties`](chi-muc.md#olappropertiesjava), [`ChangeRecorder`](bao-tri.md#changerecorderjava), [`ReadContext`](doc.md#readcontextjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`ElementRows`](ma-hoa.md#elementrowsjava), [`ElementRows.Row`](ma-hoa.md#elementrowsjava), [`RowScanner`](ma-hoa.md#rowscannerjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Index`](../schema/kieu.md#indexjava), [`StoreReader`](../store/kho.md#storereaderjava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 28
public final class ElementRowWriter {
    private final StoreTransaction tx;
    private final ReadContext read;
    private final ElementLocks locks;
    private final WritePermissions permissions;
    private final PropertyValidator properties;
    private final EndpointValidator ends;
    private final IndexMaintainer indexes;
    /** Null là không ai cần biết đồ thị này đổi gì. */
    private final ChangeRecorder recorder;
```

- **Dòng 29.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi.
- **Dòng 30.** `read`: [`ReadContext`](doc.md#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.
- **Dòng 31.** `locks`: [`ElementLocks`](#elementlocksjava). Giữ một đỉnh hoặc cạnh tới hết giao dịch rồi đọc nó, nên nội dung đọc được là mới nhất và không ai khác sửa được.
- **Dòng 32.** `permissions`: [`WritePermissions`](#writepermissionsjava). Người đang ghi được thêm, sửa, xóa loại nào.
- **Dòng 33.** `properties`: [`PropertyValidator`](#propertyvalidatorjava). Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không.
- **Dòng 34.** `ends`: [`EndpointValidator`](#endpointvalidatorjava). Hai đầu của một cạnh phải có sẵn và đúng loại.
- **Dòng 35.** `indexes`: [`IndexMaintainer`](chi-muc.md#indexmaintainerjava). Giữ bảng INDEX đi cùng với bảng chính.

### `ElementRowWriter (tạo)`

*Ai gọi: [`WriteContext.of`](#writecontextof).*

```java 39
ElementRowWriter(
        StoreTransaction tx,
        ReadContext read,
        ElementLocks locks,
        WritePermissions permissions,
        PropertyValidator properties,
        EndpointValidator ends,
        ChangeRecorder recorder) {
    this.tx = tx;
    this.read = read;
    this.locks = locks;
    this.permissions = permissions;
    this.properties = properties;
    this.ends = ends;
    this.indexes = new IndexMaintainer(tx, new UniqueConstraintChecker(tx, read.schema(), this::removeDead));
    this.recorder = recorder;
}
```

- **Dòng 53.** `this::removeDead`: Đưa một hàm của mình cho lớp khác gọi. Bộ kiểm trùng cần xóa chủ đã hết hạn nhưng không nên biết cách xóa.

### `ElementRowWriter.replace`

Đổi các dòng của `old` thành các dòng của `now`. Bên nào null là không có.

*Ai gọi: [`EdgeWriter.put`](#edgewriterput), [`EdgeWriter.remove`](#edgewriterremove), [`EdgeWriter.removeExpired`](#edgewriterremoveexpired), [`ElementRowWriter.removeVertex`](#elementrowwriterremovevertex), [`ElementRowWriter.removeEdge`](#elementrowwriterremoveedge), [`ElementRowWriter.removeDead`](#elementrowwriterremovedead) và 1 chỗ khác.*

```java 58
void replace(StoredElement old, StoredElement now) {
    if (old != null && !old.edge()) {
        ends.forget(old.element().id());
    }
    SortedMap<Row, byte[]> before = old == null ? new TreeMap<>() : ElementRows.of(read.full(), old);
    SortedMap<Row, byte[]> after = now == null ? new TreeMap<>() : ElementRows.of(read.full(), now);
    before.forEach((row, value) -> {
        if (!after.containsKey(row)) {
            delete(row, value);
        }
    });
    after.forEach((row, value) -> {
        if (!Arrays.equals(before.get(row), value)) {
            put(row, value);
        }
    });
    properties.changed(old, now);
    // Nhập lại đúng dữ liệu đang có thì không có gì để báo.
    if (recorder != null && (old == null || now == null || !same(before, after))) {
        recorder.add(old, now);
    }
}
```

- **Dòng 59.** `if (old != null && !old.edge()) {`: Đỉnh vừa đổi thì quên những gì đã nhớ về nó.
- **Dòng 60.** [`EndpointValidator.forget`](#endpointvalidatorforget): Đỉnh này vừa đổi hoặc vừa bị xóa.
- **Dòng 64.** `forEach` của `Map`: làm một việc với từng cặp khóa và giá trị. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 65.** `if (!after.containsKey(row)) {`: Dòng chỉ có ở bản cũ thì bỏ. Ví dụ tuổi từ 30 thành 31: dòng chỉ mục "30" phải mất.
- **Dòng 70.** `if (!Arrays.equals(before.get(row), value)) {`: Dòng không đổi thì không ghi. Nhập lại một file đã nhập gần như không ghi gì xuống đĩa. `equals` của `Arrays`: so hai mảng theo từng phần tử.
- **Dòng 74.** [`PropertyValidator.changed`](#propertyvalidatorchanged): Nhớ rằng `old` vừa đổi thành `now`, để cuối giao dịch biết thứ nào còn thiếu.

### `ElementRowWriter.same`

*Ai gọi: [`ElementRowWriter.replace`](#elementrowwriterreplace).*

```java 81
private static boolean same(SortedMap<Row, byte[]> before, SortedMap<Row, byte[]> after) {
    return before.size() == after.size()
            && before.entrySet().stream().allMatch(row -> Arrays.equals(row.getValue(), after.get(row.getKey())));
}
```

- **Dòng 83.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.

### `ElementRowWriter.put`

*Ai gọi: [`ElementRowWriter.replace`](#elementrowwriterreplace).*

```java 86
private void put(Row row, byte[] value) {
    if (row.table() == Table.INDEX) {
        indexes.put(row.key(), value);
    } else {
        tx.put(row.table(), row.key(), value);
    }
}
```

### `ElementRowWriter.delete`

*Ai gọi: [`ElementRowWriter.replace`](#elementrowwriterreplace).*

```java 94
private void delete(Row row, byte[] value) {
    if (row.table() == Table.INDEX) {
        indexes.delete(row.key(), value);
    } else {
        tx.delete(row.table(), row.key());
    }
}
```

### `ElementRowWriter.removeVertex`

Xóa đỉnh cùng mọi cạnh và mọi giá trị OLAP của nó. Bên gọi đang giữ đỉnh này.

*Ai gọi: [`ElementRowWriter.removeDead`](#elementrowwriterremovedead), [`VertexWriter.add`](#vertexwriteradd), [`VertexWriter.remove`](#vertexwriterremove), [`VertexWriter.removeExpired`](#vertexwriterremoveexpired).*

```java 103
void removeVertex(StoredElement vertex) {
    removeEdges(vertex.element().id(), Integer.MAX_VALUE);
    read.full().olap().forEach(key -> OlapProperties.write(tx, vertex, key, null));
    replace(vertex, null);
}
```

- **Dòng 104.** [`ElementRowWriter.removeEdges`](#elementrowwriterremoveedges): Xóa tối đa `limit` cạnh của một đỉnh, trả về số cạnh đã xóa.
- **Dòng 105.** `full` chứ không phải `schema`: người xóa không thấy hết thuộc tính thì vẫn phải dọn hết, nếu không để lại rác. `forEach` của `Iterable`: làm một việc với từng phần tử.
- **Dòng 106.** [`ElementRowWriter.replace`](#elementrowwriterreplace): Đổi các dòng của `old` thành các dòng của `now`.

### `ElementRowWriter.removeEdges`

Xóa tối đa `limit` cạnh của một đỉnh, trả về số cạnh đã xóa.

*Ai gọi: [`ElementRowWriter.removeVertex`](#elementrowwriterremovevertex), [`VertexWriter.removeEdgesBefore`](#vertexwriterremoveedgesbefore).*

```java 110
int removeEdges(Object vertex, int limit) {
    byte[] prefix = ElementCodec.edgesOf(vertex, read.full(), null);
    List<byte[]> found = Stream.of(Table.OUT, Table.IN)
            .flatMap(table -> RowScanner.scan(tx, table, prefix, StoreReader.after(prefix))
                    .map(entry -> table == Table.OUT ? entry.key() : outKey(entry)))
            .limit(limit)
            .toList();
    found.forEach(this::removeEdge);
    return found.size();
}
```

- **Dòng 111.** [`ElementCodec.edgesOf`](ma-hoa.md#elementcodecedgesof): Phần đầu khóa của mọi cạnh gắn với một đỉnh.
- **Dòng 112.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.
- **Dòng 113.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng. [`StoreReader.after`](../store/kho.md#storereaderafter): Khóa nhỏ nhất đứng sau mọi khóa bắt đầu bằng `prefix`, null nếu không có khóa nào như vậy.
- **Dòng 114.** `table == Table.OUT ? entry.key() : outKey(entry)`: Dòng ở `IN` được đổi về khóa ở `OUT`, để phần sau chỉ biết một loại khóa.
- **Dòng 115.** `.limit(limit)`: Gom khóa vào danh sách rồi mới xóa. Vừa quét vừa xóa trên cùng một con trỏ thì RocksDB cho kết quả không đoán được. `limit` của `Stream`: chỉ lấy từng ấy phần tử đầu.
- **Dòng 117.** [`ElementRowWriter.removeEdge`](#elementrowwriterremoveedge): Xóa cạnh ở khóa này của bảng OUT, kể cả khi loại của nó đang bị dọn.

### `ElementRowWriter.removeEdge`

Xóa cạnh ở khóa này của bảng OUT, kể cả khi loại của nó đang bị dọn.

*Ai gọi: [`WriteSession.removeEdgeAt`](phien.md#writesessionremoveedgeat), [`ElementRowWriter.removeEdges`](#elementrowwriterremoveedges).*

```java 122
public void removeEdge(byte[] outKey) {
    StoredElement old = locks.edgeAt(outKey);
    if (old == null) {
        return;
    }
    permissions.remove(old);
    replace(old, null);
}
```

- **Dòng 124.** `if (old == null) {`: Cạnh nối đỉnh với chính nó có ở cả `OUT` lẫn `IN` nên được gọi hai lần. Lần hai không còn gì để xóa.
- **Dòng 127.** [`WritePermissions.remove`](#writepermissionsremove): Thứ đã hết hạn hoặc đang bị dọn thì ai cũng dọn hộ được.

### `ElementRowWriter.outKey`

*Ai gọi: [`ElementRowWriter.removeEdges`](#elementrowwriterremoveedges).*

```java 131
private byte[] outKey(RowScanner.Entry incoming) {
    return ElementCodec.outKey(((Edge) ElementCodec.edge(read.full(), incoming.key(), incoming.value(), true)
                    .element())
            .id());
}
```

- **Dòng 132.** [`ElementCodec.edge`](ma-hoa.md#elementcodecedge): Cạnh nằm ở `key` của bảng OUT, hoặc của bảng IN nếu `incoming`.

### `ElementRowWriter.addToIndex`

Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng.

Việc dựng chỉ mục chạy cùng lúc với người dùng. Giữ khóa từng đỉnh rồi đọc lại bảo đảm chỉ mục nhận giá trị mới nhất.

*Ai gọi: [`WriteSession.addToIndex`](phien.md#writesessionaddtoindex).*

```java 138
public void addToIndex(Index index, boolean edge, byte[] key) {
    // Giữ lock trước rồi mới đọc, nên nội dung đọc được là mới nhất và không ai sửa được cho tới khi xong.
    StoredElement stored = locks.at(edge, key);
    if (stored != null) {
        indexes.add(index, stored);
    }
}
```

- **Dòng 142.** [`IndexMaintainer.add`](chi-muc.md#indexmaintaineradd): Đưa một đỉnh hoặc cạnh có sẵn vào một chỉ mục đang dựng.

### `ElementRowWriter.removeDead`

*Ai gọi: [`ElementRowWriter`](#elementrowwriter-tạo).*

```java 146
private boolean removeDead(boolean edge, byte[] key) {
    StoredElement owner = locks.at(edge, key);
    if (owner == null || read.visibility().alive(owner)) {
        return false;
    }
    if (edge) {
        replace(owner, null);
    } else {
        removeVertex(owner);
    }
    return true;
}
```

- **Dòng 148.** `if (owner == null || read.visibility().alive(owner)) {`: Còn sống thì đúng là trùng, trả về false để bên kia báo lỗi.
- **Dòng 154.** [`ElementRowWriter.removeVertex`](#elementrowwriterremovevertex): Xóa đỉnh cùng mọi cạnh và mọi giá trị OLAP của nó.

## `EndpointValidator.java`

*Lớp, 62 dòng, `graphdata/write/EndpointValidator.java`.*

Hai đầu của một cạnh phải có sẵn và đúng loại.

Không cho phép cạnh nối vào hư không. Cơ sở dữ liệu SQL gọi luật này là *khóa ngoại*.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`EdgeId`](kieu.md#edgeidjava), [`ReadContext`](doc.md#readcontextjava), [`ElementCodec`](ma-hoa.md#elementcodecjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`StoreTransaction`](../store/kho.md#storetransactionjava), [`Table`](../store/kho.md#tablejava).

### Khai báo

```java 18
public final class EndpointValidator {
    private final StoreTransaction tx;
    private final ReadContext read;
    /**
     * Những đỉnh giao dịch này đang giữ và đã biết là dùng làm đầu cạnh được: ID → loại. Một đỉnh hay có mặt ở nhiều
     * cạnh.
     */
    private final Map<Object, VertexLabel> known = new HashMap<>();

    EndpointValidator(StoreTransaction tx, ReadContext read) {
        this.tx = tx;
        this.read = read;
    }
```

- **Dòng 19.** `tx`: [`StoreTransaction`](../store/kho.md#storetransactionjava). Một giao dịch ghi.
- **Dòng 20.** `read`: [`ReadContext`](doc.md#readcontextjava). Những gì mọi phần của một lần đọc dùng chung.
- **Dòng 25.** Nhập 10.000 lần chuyển tiền của cùng một người thì chỉ kiểm người đó một lần.

### `EndpointValidator.require`

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd).*

```java 32
void require(EdgeLabel label, EdgeId id) {
    require("nguồn", read.schema().vertexLabel(label.sourceLabel()), id.source());
    require("đích", read.schema().vertexLabel(label.targetLabel()), id.target());
}
```

- **Dòng 33.** [`EndpointValidator.require`](#endpointvalidatorrequire-2): Giữ đỉnh ở đầu cạnh để không ai xóa được trong lúc đang nối, rồi kiểm tra loại của nó.

### `EndpointValidator.require (2)`

Giữ đỉnh ở đầu cạnh để không ai xóa được trong lúc đang nối, rồi kiểm tra loại của nó.

*Ai gọi: [`EndpointValidator.require`](#endpointvalidatorrequire).*

```java 38
private void require(String which, VertexLabel label, Object id) {
    VertexLabel before = known.get(id);
    if (before != null && before.id() == label.id()) {
        return;
    }
    byte[] key = ElementCodec.vertexKey(id);
    byte[] content = tx.share(Table.VERTEX, key);
    StoredElement end = content == null ? null : ElementCodec.vertex(read.full(), key, content);
    if (end == null || !read.visibility().visible(end)) {
        throw bad("Không có đỉnh %s '%s'", which, id);
    }
    check(end.label().id() == label.id(), "Đỉnh %s '%s' phải thuộc loại '%s'", which, id, label.name());
    known.put(id, label);
}
```

- **Dòng 44.** `byte[] content = tx.share(Table.VERTEX, key);`: Khóa **dùng chung**: nhiều người cùng nối vào An được, nhưng không ai xóa được An. Nếu dùng khóa riêng thì mọi lần chuyển tiền tới một tài khoản lớn phải xếp hàng.
- **Dòng 45.** [`ElementCodec.vertex`](ma-hoa.md#elementcodecvertex): Đỉnh nằm ở `key`, hoặc null nếu loại của nó không còn.
- **Dòng 46.** [`ElementVisibility.visible`](doc.md#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.
- **Dòng 49.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.

### `EndpointValidator.forget`

Đỉnh này vừa đổi hoặc vừa bị xóa.

*Ai gọi: [`ElementRowWriter.replace`](#elementrowwriterreplace).*

```java 54
void forget(Object id) {
    known.remove(id);
}
```

### `EndpointValidator.forgetAll`

Một phần của giao dịch vừa bị bỏ, và những lock lấy trong phần đó cũng được nhả.

Gọi khi một phần giao dịch bị bỏ. Khóa lấy trong phần đó đã nhả, nên điều đã nhớ không còn chắc nữa.

*Ai gọi: [`WriteSession.attempt`](phien.md#writesessionattempt).*

```java 59
public void forgetAll() {
    known.clear();
}
```

## `ExpirationPolicy.java`

*Lớp, 27 dòng, `graphdata/write/ExpirationPolicy.java`.*

Một đỉnh hoặc cạnh sống tới lúc nào.

Hạn sống (*TTL*) khai báo ở loại, ví dụ "phiên đăng nhập sống 30 phút".

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ZoneId` (tên múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Label`](../schema/kieu.md#labeljava).

### Khai báo

```java 9
public final class ExpirationPolicy {
    private final long now;

    ExpirationPolicy(long now) {
        this.now = now;
    }
```

### `ExpirationPolicy.expiry`

Thời hạn tính từ thuộc tính mốc, hoặc từ lần ghi này. 0 là không hết hạn.

*Ai gọi: [`EdgeWriter.put`](#edgewriterput), [`VertexWriter.put`](#vertexwriterput).*

```java 17
long expiry(Label label, Map<String, Object> properties) {
    if (label.ttl() == 0) {
        return 0;
    }
    Object start = label.ttlStartTime() == null ? null : properties.get(label.ttlStartTime());
    long from = start instanceof LocalDateTime time
            ? time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            : now;
    return Math.max(1, from + label.ttl());
}
```

- **Dòng 18.** [`Label.ttl`](../schema/kieu.md#labeljava): Thời hạn sống tính bằng mili giây, 0 là không hết hạn.
- **Dòng 21.** [`Label.ttlStartTime`](../schema/kieu.md#labeljava): Thuộc tính ngày giờ dùng làm mốc tính thời hạn.
- **Dòng 22.** `long from = start instanceof LocalDateTime time`: Tính từ một thuộc tính ngày giờ nếu loại có khai báo mốc, không thì tính từ lúc ghi. `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.
- **Dòng 23.** `LocalDateTime` không có múi giờ. Gắn múi giờ của máy chủ vào rồi mới đổi thành mili giây. `toEpochMilli` của `Instant`: thời điểm viết thành số phần nghìn giây từ 1970.
- **Dòng 25.** `return Math.max(1, from + label.ttl());`: Mốc ở trước năm 1970 có thể ra 0 hoặc số âm, mà 0 lại nghĩa là "không hết hạn". Chặn ở 1 để nó hết hạn ngay. `max` của `Math`: lấy số lớn hơn.

## `PropertyMerger.java`

*Lớp, 82 dòng, `graphdata/write/PropertyMerger.java`.*

Gộp giá trị mới với giá trị đang có: theo khai báo của thuộc tính (cộng dồn, lấy lớn nhất…), hoặc theo cách người gọi yêu cầu.

Có hai loại luật gộp: khai báo sẵn ở thuộc tính (luôn áp dụng) và do người gọi đưa vào (chỉ lần này).

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashMap` (bảng tra nhanh, không giữ thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).

**Dùng của dự án:** [`Merge`](kieu.md#mergejava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Property`](../schema/kieu.md#propertyjava), [`PropertyKey.AggregateType`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 17
public final class PropertyMerger {
    private final Schema full;
    private final Schema schema;
    private final PropertyValidator properties;

    PropertyMerger(Schema full, Schema schema, PropertyValidator properties) {
        this.full = full;
        this.schema = schema;
        this.properties = properties;
    }
```

- **Dòng 18.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 20.** `properties`: [`PropertyValidator`](#propertyvalidatorjava). Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không.

### `PropertyMerger.onto`

Ghi đè lên `old`: thay mọi thuộc tính, trừ những thuộc tính khai báo là phải gộp và những thuộc tính người ghi không được xem.

Ghi đè nhưng chừa hai thứ: thuộc tính cộng dồn, và thuộc tính người ghi **không được xem**. Không chừa loại thứ hai thì người ít quyền sửa một đỉnh sẽ lặng lẽ xóa mất phần họ không thấy.

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`VertexWriter.add`](#vertexwriteradd).*

```java 32
Map<String, Object> onto(StoredElement old, Map<String, Object> written) {
    Set<String> aggregates = full.aggregates(old.label()).keySet();
    Set<String> hidden = schema.hidden(old.label());
    if (aggregates.isEmpty() && hidden.isEmpty()) {
        return written;
    }
    Map<String, Object> kept = new HashMap<>(old.element().properties());
    kept.keySet().removeIf(name -> !aggregates.contains(name) && !hidden.contains(name));
    return properties.combine(old.label(), kept, aggregate(old, written));
}
```

- **Dòng 33.** [`Schema.aggregates`](../schema/kieu.md#schemaaggregates): Những thuộc tính của loại này mà ghi thêm lần nữa thì phải gộp với giá trị đang có: tên thuộc tính → cách gộp.
- **Dòng 34.** [`Schema.hidden`](../schema/kieu.md#schemahidden): Những thuộc tính của loại này mà người đang xem không được biết.
- **Dòng 38.** [`Element.properties`](kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.
- **Dòng 39.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện.
- **Dòng 40.** [`PropertyValidator.combine`](#propertyvalidatorcombine): Ghép `changes` vào `base`, kiểm tra kiểu và những thuộc tính bắt buộc. [`PropertyMerger.aggregate`](#propertymergeraggregate): Thuộc tính nào khai báo là phải gộp thì gộp giá trị mới với giá trị đang có.

### `PropertyMerger.aggregate`

Thuộc tính nào khai báo là phải gộp thì gộp giá trị mới với giá trị đang có.

*Ai gọi: [`EdgeWriter.update`](#edgewriterupdate), [`PropertyMerger.onto`](#propertymergeronto), [`PropertyMerger.merge`](#propertymergermerge), [`VertexWriter.update`](#vertexwriterupdate).*

```java 44
Map<String, Object> aggregate(StoredElement old, Map<String, ?> values) {
    Map<String, Object> all = new HashMap<>(values);
    full.aggregates(old.label()).forEach((name, type) -> {
        Object before = old.value(name);
        Object after = Values.parse(old.label().property(name).orElseThrow(), values.get(name));
        if (before != null && after != null) {
            all.put(name, aggregate(type, before, after));
        }
    });
    return all;
}
```

- **Dòng 48.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.
- **Dòng 49.** `if (before != null && after != null)`: Thiếu một bên thì không có gì để gộp, giữ nguyên giá trị mới.

### `PropertyMerger.aggregate (2)`

*Ai gọi: [`PropertyMerger.aggregate`](#propertymergeraggregate).*

```java 56
private static Object aggregate(AggregateType type, Object before, Object after) {
    return switch (type) {
        case NONE -> after;
        case OLD -> before;
        case MAX -> Merge.BIGGER.apply(before, after);
        case MIN -> Merge.SMALLER.apply(before, after);
        case SUM -> Merge.SUM.apply(before, after);
        case SET -> Merge.UNION.apply(before, after);
        case LIST -> Merge.APPEND.apply(before, after);
    };
}
```

- **Dòng 57.** `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 60.** [`Merge.apply`](kieu.md#mergeapply): Hai giá trị đều đã đúng kiểu và không trống.

### `PropertyMerger.merge`

Như `aggregate`, rồi gộp thêm theo `rules` của người gọi.

*Ai gọi: [`EdgeWriter.merge`](#edgewritermerge), [`VertexWriter.merge`](#vertexwritermerge).*

```java 69
Map<String, Object> merge(StoredElement old, Map<String, ?> values, Map<String, Merge> rules) {
    Map<String, Object> changes = aggregate(old, values);
    for (Map.Entry<String, Merge> rule : rules.entrySet()) {
        String name = rule.getKey();
        Property property = old.label().property(name).orElse(null);
        Object before = property == null ? null : old.value(name);
        Object after = property == null ? null : Values.parse(property, values.get(name));
        if (before != null && after != null) {
            changes.put(name, rule.getValue().apply(before, after));
        }
    }
    return changes;
}
```

- **Dòng 71.** `for (Map.Entry<String, Merge> rule : rules.entrySet()) {`: Tên không có trong loại thì bỏ qua ở đây, `combine` sẽ báo lỗi rõ hơn. `entrySet` của `Map`: đi qua từng cặp khóa và giá trị. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 73.** `orElse` của `Optional`: có thì lấy ra, không có thì dùng giá trị này.

## `PropertyValidator.java`

*Lớp, 120 dòng, `graphdata/write/PropertyValidator.java`.*

Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không.

Mọi giá trị từ ngoài vào đều qua đây trước khi xuống đĩa.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `HashMap` (bảng tra nhanh, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`AlgorithmResults`](hop-dong.md#algorithmresultsjava), [`ElementRows`](ma-hoa.md#elementrowsjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`Index`](../schema/kieu.md#indexjava), [`Label`](../schema/kieu.md#labeljava), [`Property`](../schema/kieu.md#propertyjava), [`Schema`](../schema/kieu.md#schemajava), [`Values`](../schema/kieu.md#valuesjava).

### Khai báo

```java 20
public final class PropertyValidator {
    private final Schema full;
    /** Những đỉnh, cạnh đang thiếu thuộc tính bắt buộc: ID → câu báo lỗi. Xem {@link #completeLater}. */
    private final Map<Object, String> incomplete = new LinkedHashMap<>();

    private boolean completeLater;

    PropertyValidator(Schema full) {
        this.full = full;
    }
```

- **Dòng 21.** `full`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.

### `PropertyValidator.completeLater`

Từ đây chỉ kiểm tra thuộc tính bắt buộc ở cuối giao dịch.

*Ai gọi: [`WriteSession.completeLater`](phien.md#writesessioncompletelater).*

```java 32
public void completeLater() {
    completeLater = true;
}
```

### `PropertyValidator.requireComplete`

Gọi ở cuối giao dịch: còn thứ nào thiếu thì báo lỗi.

*Ai gọi: [`WriteSession.finish`](phien.md#writesessionfinish).*

```java 37
public void requireComplete() {
    incomplete.values().stream().findFirst().ifPresent(message -> {
        throw bad(message);
    });
}
```

- **Dòng 38.** `incomplete.values().stream().findFirst().ifPresent(`: Chỉ báo lỗi đầu tiên. `LinkedHashMap` bảo đảm đó là lỗi xảy ra trước nhất. `ifPresent` của `Optional`: có thì làm, không có thì thôi. `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có.

### `PropertyValidator.changed`

Nhớ rằng `old` vừa đổi thành `now`, để cuối giao dịch biết thứ nào còn thiếu. Bên nào null là không có.

*Ai gọi: [`ElementRowWriter.replace`](#elementrowwriterreplace).*

```java 47
void changed(StoredElement old, StoredElement now) {
    if (!completeLater) {
        return;
    }
    if (old != null) {
        incomplete.remove(old.element().id());
    }
    if (now == null) {
        return;
    }
    now.label().properties().stream()
            .filter(property ->
                    !property.nullable() && !now.element().properties().containsKey(property.name()))
            .findFirst()
            .ifPresent(property -> incomplete.put(now.element().id(), lacking(property, now.label())));
}
```

- **Dòng 58.** `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.
- **Dòng 59.** [`Element.properties`](kieu.md#elementjava): Thuộc tính đang có giá trị, theo thứ tự khai báo.

### `PropertyValidator.change`

Thuộc tính của `old` sau khi sửa. Thuộc tính tạo nên ID thì không sửa được.

*Ai gọi: [`EdgeWriter.update`](#edgewriterupdate-2), [`VertexWriter.update`](#vertexwriterupdate-2).*

```java 65
Map<String, Object> change(StoredElement old, Map<String, ?> changes) {
    for (String key : old.label().keys()) {
        if (!changes.containsKey(key)) {
            continue;
        }
        Object wanted = Values.parse(old.label().property(key).orElseThrow(), changes.get(key));
        check(old.value(key).equals(wanted), "Không sửa được '%s' vì nó tạo nên ID", key);
    }
    return combine(old.label(), old.element().properties(), changes);
}
```

- **Dòng 66.** [`Label.keys`](../schema/kieu.md#labeljava): Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh.
- **Dòng 68.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 70.** [`Values.parse`](../schema/kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.
- **Dòng 71.** ID của An là `1:An`. Đổi tên thành Ân thì ID phải đổi, và mọi cạnh cũng phải đổi theo. Gửi lại đúng giá trị cũ thì cho qua, vì màn hình hay gửi cả bộ thuộc tính.
- **Dòng 73.** [`PropertyValidator.combine`](#propertyvalidatorcombine): Ghép `changes` vào `base`, kiểm tra kiểu và những thuộc tính bắt buộc.

### `PropertyValidator.combine`

Ghép `changes` vào `base`, kiểm tra kiểu và những thuộc tính bắt buộc.

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`PropertyMerger.onto`](#propertymergeronto), [`PropertyValidator.change`](#propertyvalidatorchange), [`VertexWriter.add`](#vertexwriteradd), [`WriteContext.fresh`](#writecontextfresh).*

```java 77
Map<String, Object> combine(Label label, Map<String, Object> base, Map<String, ?> changes) {
    Map<String, Object> merged = new HashMap<>(base);
    if (changes != null) {
        changes.forEach((name, raw) -> {
            check(!AlgorithmResults.isResult(name), "'%s' là kết quả của thuật toán nên không sửa được", name);
            Property property = label.property(name)
                    .orElseThrow(() -> bad("Loại '%s' không có thuộc tính '%s'", label.name(), name));
            Object value = Values.parse(property, raw);
            if (value == null) {
                merged.remove(name);
            } else {
                merged.put(name, value);
            }
        });
    }
    Map<String, Object> defaults = full.defaults(label);
    Map<String, Object> ordered = new LinkedHashMap<>();
    for (Property property : label.properties()) {
        Object value = merged.getOrDefault(property.name(), defaults.get(property.name()));
        if (value == null && !property.nullable() && !completeLater) {
            throw bad(lacking(property, label));
        }
        if (value != null) {
            ordered.put(property.name(), value);
        }
    }
    for (Index index : label.propertyIndexes()) {
        check(
                index.type() != Index.Type.UNIQUE
                        || index.fields().stream()
                                .map(ordered::get)
                                .noneMatch(value -> value instanceof String text
                                        && text.length() > ElementRows.LONGEST_INDEXED),
                "Giá trị trong chỉ mục duy nhất '%s' dài tối đa %d ký tự",
                index.name(),
                ElementRows.LONGEST_INDEXED);
    }
    return Collections.unmodifiableMap(ordered);
}
```

- **Dòng 81.** [`AlgorithmResults.isResult`](hop-dong.md#algorithmresultsisresult): Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo.
- **Dòng 85.** `if (value == null) {`: Null là "bỏ thuộc tính này đi", không cất null.
- **Dòng 92.** [`Schema.defaults`](../schema/kieu.md#schemadefaults): Giá trị mà đỉnh hoặc cạnh loại này được coi là có khi thiếu thuộc tính: tên thuộc tính → giá trị đúng kiểu.
- **Dòng 93.** `Map<String, Object> ordered = new LinkedHashMap<>();`: Xếp theo thứ tự khai báo. Hai đỉnh cùng thuộc tính thì ra cùng dãy byte, nên so "có đổi không" chỉ là so byte.
- **Dòng 95.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế.
- **Dòng 96.** Ở chế độ kiểm sau thì chỉ nhớ lại, xem `changed`.
- **Dòng 108.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.
- **Dòng 109.** `text.length() > ElementRows.LONGEST_INDEXED`: Chỉ mục duy nhất không được cắt chữ: hai chữ khác nhau ở ký tự thứ 600 sẽ bị coi là trùng. Vì vậy từ chối chữ quá dài.
- **Dòng 114.** `unmodifiableMap` của `Collections`: nhìn được mà không sửa được.

### `PropertyValidator.lacking`

*Ai gọi: [`PropertyValidator.changed`](#propertyvalidatorchanged), [`PropertyValidator.combine`](#propertyvalidatorcombine).*

```java 117
private static String lacking(Property property, Label label) {
    return "Thiếu thuộc tính '" + property.name() + "' của loại '" + label.name() + "'";
}
```

## `VertexWriter.java`

*Lớp, 197 dòng, `graphdata/write/VertexWriter.java`.*

Thêm, sửa, gộp, xóa đỉnh.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Ids`](kieu.md#idsjava), [`IfExists`](kieu.md#ifexistsjava), [`Merge`](kieu.md#mergejava), [`Vertex`](kieu.md#vertexjava), [`OlapProperties`](chi-muc.md#olappropertiesjava), [`ElementVisibility`](doc.md#elementvisibilityjava), [`VertexReader`](doc.md#vertexreaderjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`PropertyKey`](../schema/kieu.md#propertykeyjava), [`Schema`](../schema/kieu.md#schemajava), [`VertexLabel`](../schema/kieu.md#vertexlabeljava), [`VertexLabel.IdStrategy`](../schema/kieu.md#vertexlabeljava).

### Khai báo

```java 22
public final class VertexWriter {
    private final WriteContext context;
    private final ElementVisibility visibility;
    private boolean keepIds;
```

- **Dòng 23.** `context`: [`WriteContext`](#writecontextjava). Những gì mọi phần của một giao dịch ghi dùng chung.
- **Dòng 24.** `visibility`: [`ElementVisibility`](doc.md#elementvisibilityjava). Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì.

### `VertexWriter (tạo)`

*Ai gọi: [`WriteSession`](phien.md#writesession-tạo).*

```java 27
public VertexWriter(WriteContext context) {
    this.context = context;
    this.visibility = context.read().visibility();
}
```

### `VertexWriter.keepIds`

Từ đây nhận cả ID đưa vào cho những loại đỉnh mà bình thường tự sinh ID.

*Ai gọi: [`WriteSession.keepIds`](phien.md#writesessionkeepids).*

```java 33
public void keepIds() {
    keepIds = true;
}
```

### `VertexWriter.usesGivenId`

*Ai gọi: [`VertexWriter.add`](#vertexwriteradd).*

```java 37
private boolean usesGivenId(VertexLabel label, Object id) {
    return switch (label.idStrategy()) {
        case PRIMARY_KEY -> false;
        case AUTOMATIC -> keepIds && id != null;
        case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> true;
    };
}
```

### `VertexWriter.makeId`

*Ai gọi: [`VertexWriter.add`](#vertexwriteradd).*

```java 45
private static Object makeId(VertexLabel label, Map<String, Object> properties) {
    if (label.idStrategy() == IdStrategy.PRIMARY_KEY) {
        return Ids.primary(label, properties);
    }
    return Ids.next();
}
```

- **Dòng 47.** [`Ids.primary`](kieu.md#idsprimary): ID của đỉnh đặt theo khóa chính, ví dụ `1:An`.
- **Dòng 49.** [`Ids.next`](kieu.md#idsnext): Số tự sinh, luôn tăng.

### `VertexWriter.add`

Hàm dài nhất trong thư mục, vì có năm cách đặt ID và ba cách xử lý khi trùng. Đọc từ trên xuống theo thứ tự: quyền, kiểu, ID, giữ khóa, so với bản cũ, ghi.

*Ai gọi: [`WriteSession.addVertex`](phien.md#writesessionaddvertex-2), [`VertexWriter.merge`](#vertexwritermerge).*

```java 52
public Vertex add(String labelName, Object id, Map<String, ?> values, IfExists rule) {
    VertexLabel label = context.read().schema().vertexLabel(labelName);
    context.permissions().write(label, values);
    Map<String, Object> properties = context.properties().combine(label, Map.of(), values);
    boolean given = usesGivenId(label, id);
    Object vertexId = given ? Ids.parse(label, id) : makeId(label, properties);
    check(given || id == null || id.equals(vertexId), "Loại đỉnh '%s' tự đặt ID, không nhận ID đưa vào", labelName);
    StoredElement old = context.locks().vertex(vertexId);
    while (!given && label.idStrategy() == IdStrategy.AUTOMATIC && old != null) {
        vertexId = Ids.next();
        old = context.locks().vertex(vertexId);
    }
    if (old != null && !visibility.alive(old)) {
        // Đỉnh cũ đã hết hạn nhưng chưa được dọn: bỏ hẳn, để đỉnh mới không thừa hưởng cạnh của nó.
        context.rows().removeVertex(old);
        old = null;
    }
    // Có thật nhưng người này không được xem, nên không nói gì hơn ngoài việc ID đã có chủ.
    if (old != null && !visibility.readable(old.label())) {
        throw conflict("ID '%s' đã được dùng, hãy chọn ID khác", vertexId);
    }
    if (old != null && old.label().id() != label.id()) {
        throw conflict(
                "Đỉnh '%s' đã có và thuộc loại '%s'", vertexId, old.label().name());
    }
    if (old != null && rule == IfExists.FAIL) {
        throw conflict("Đã có đỉnh '%s'", vertexId);
    }
    if (old != null && rule == IfExists.KEEP) {
        return (Vertex) visibility.show(old);
    }
    VertexLabel whole = context.read().full().vertexLabel(label.id());
    return put(
            old,
            vertexId,
            whole,
            old == null
                    ? context.fresh(label, whole, properties)
                    : context.merger().onto(old, properties));
}
```

- **Dòng 55.** [`PropertyValidator.combine`](#propertyvalidatorcombine): Ghép `changes` vào `base`, kiểm tra kiểu và những thuộc tính bắt buộc.
- **Dòng 57.** [`Ids.parse`](kieu.md#idsparse): ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh dùng.
- **Dòng 58.** `check(given || id == null || id.equals(vertexId)`: Loại dùng khóa chính mà gửi kèm ID thì chỉ chấp nhận khi khớp với ID tính ra.
- **Dòng 60.** Số tự sinh mà đã có chủ (ví dụ do khôi phục từ bản sao) thì lấy số khác.
- **Dòng 64.** [`ElementVisibility.alive`](doc.md#elementvisibilityalive): Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn.
- **Dòng 66.** `context.rows().removeVertex(old);`: Phiên đăng nhập cũ đã hết hạn, tạo phiên mới cùng ID. Không dọn thì phiên mới thừa hưởng cạnh của phiên cũ.
- **Dòng 71.** Mã 409. Câu này buộc phải tiết lộ là ID có chủ, nhưng không nói chủ là loại gì.
- **Dòng 73.** [`Label.id`](../schema/kieu.md#labeljava): Số hiệu ghi xuống RocksDB.
- **Dòng 81.** [`ElementVisibility.show`](doc.md#elementvisibilityshow): Phần của đỉnh hoặc cạnh này mà người đang đọc được xem: mọi thuộc tính trừ những thuộc tính bị giấu.
- **Dòng 89.** [`WriteContext.fresh`](#writecontextfresh): Thuộc tính đầy đủ của một đỉnh hoặc cạnh mới.
- **Dòng 90.** [`PropertyMerger.onto`](#propertymergeronto): Ghi đè lên `old`: thay mọi thuộc tính, trừ những thuộc tính khai báo là phải gộp và những thuộc tính người ghi không được xem.

### `VertexWriter.update`

*Ai gọi: [`WriteSession.updateVertex`](phien.md#writesessionupdatevertex).*

```java 93
public Vertex update(Object id, Map<String, ?> changes) {
    StoredElement old = existing(id);
    return update(old, context.merger().aggregate(old, changes));
}
```

- **Dòng 95.** [`PropertyMerger.aggregate`](#propertymergeraggregate): Thuộc tính nào khai báo là phải gộp thì gộp giá trị mới với giá trị đang có.

### `VertexWriter.update (2)`

*Ai gọi: [`VertexWriter.update`](#vertexwriterupdate), [`VertexWriter.merge`](#vertexwritermerge).*

```java 98
private Vertex update(StoredElement old, Map<String, ?> changes) {
    context.permissions().write(old.label(), changes);
    return put(
            old,
            old.element().id(),
            (VertexLabel) old.label(),
            context.properties().change(old, changes));
}
```

- **Dòng 104.** [`PropertyValidator.change`](#propertyvalidatorchange): Thuộc tính của `old` sau khi sửa.

### `VertexWriter.put`

- `old`: đỉnh đang mang ID này, null là chưa có

*Ai gọi: [`VertexWriter.add`](#vertexwriteradd), [`VertexWriter.update`](#vertexwriterupdate-2).*

```java 108
private Vertex put(StoredElement old, Object id, VertexLabel label, Map<String, Object> properties) {
    StoredElement now = new StoredElement(
            new Vertex(id, label.name(), properties),
            label,
            context.expiration().expiry(label, properties));
    context.rows().replace(old, now);
    return (Vertex) visibility.show(now);
}
```

- **Dòng 112.** [`ExpirationPolicy.expiry`](#expirationpolicyexpiry): Thời hạn tính từ thuộc tính mốc, hoặc từ lần ghi này.
- **Dòng 113.** [`ElementRowWriter.replace`](#elementrowwriterreplace): Đổi các dòng của `old` thành các dòng của `now`.

### `VertexWriter.merge`

Có rồi thì chỉ đụng tới những thuộc tính nằm trong `values`.

*Ai gọi: [`WriteSession.mergeVertex`](phien.md#writesessionmergevertex).*

```java 118
public Vertex merge(String labelName, Object id, Map<String, ?> values, Map<String, Merge> rules) {
    VertexLabel label = context.read().schema().vertexLabel(labelName);
    if (label.idStrategy() == IdStrategy.AUTOMATIC) {
        return add(labelName, id, values, IfExists.REPLACE);
    }
    boolean primary = label.idStrategy() == IdStrategy.PRIMARY_KEY;
    // Thiếu khóa thì để add báo lỗi.
    if (primary && label.primaryKeys().stream().anyMatch(key -> values.get(key) == null)) {
        return add(labelName, id, values, IfExists.REPLACE);
    }
    Object vertexId = primary
            ? VertexReader.id(
                    label, label.primaryKeys().stream().map(values::get).toList())
            : Ids.parse(label, id);
    StoredElement old = context.locks().vertex(vertexId);
    if (!visibility.visible(old) || old.label().id() != label.id()) {
        return add(labelName, id, values, IfExists.REPLACE);
    }
    return update(old, context.merger().merge(old, values, rules));
}
```

- **Dòng 120.** `if (label.idStrategy() == IdStrategy.AUTOMATIC) {`: ID tự sinh thì không có gì để nhận ra bản cũ, luôn là thêm mới.
- **Dòng 129.** [`VertexReader.id`](doc.md#vertexreaderid): ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID.
- **Dòng 133.** [`ElementVisibility.visible`](doc.md#elementvisibilityvisible): Còn tồn tại, và người này được xem loại của nó.
- **Dòng 136.** [`PropertyMerger.merge`](#propertymergermerge): Như `aggregate`, rồi gộp thêm theo `rules` của người gọi.

### `VertexWriter.writeOlap`

Ghi thuộc tính OLAP, không đụng tới thuộc tính thường.

*Ai gọi: [`WriteSession.writeOlap`](phien.md#writesessionwriteolap).*

```java 140
public Vertex writeOlap(Object id, Map<String, ?> values) {
    StoredElement vertex = existing(id);
    context.permissions().write(vertex.label(), values);
    Schema full = context.read().full();
    values.forEach((name, value) -> {
        PropertyKey key = full.property(name);
        check(full.olap().contains(key), "'%s' là thuộc tính thường, phải ghi cùng với loại của đỉnh", name);
        OlapProperties.write(context.tx(), vertex, key, value);
    });
    return (Vertex) visibility.show(vertex);
}
```

- **Dòng 146.** `check(full.olap().contains(key)`: Địa chỉ này chỉ dành cho thuộc tính kết quả tính toán.
- **Dòng 147.** [`OlapProperties.write`](chi-muc.md#olappropertieswrite): Ghi một giá trị, null là bỏ.

### `VertexWriter.existing`

*Ai gọi: [`VertexWriter.update`](#vertexwriterupdate), [`VertexWriter.writeOlap`](#vertexwriterwriteolap).*

```java 152
private StoredElement existing(Object id) {
    StoredElement vertex = context.locks().vertex(id);
    if (!visibility.visible(vertex)) {
        throw missing("Không có đỉnh '%s'", id);
    }
    return vertex;
}
```

### `VertexWriter.remove`

Trả về false nếu không có đỉnh này, hoặc không được xem.

*Ai gọi: [`WriteSession.removeVertex`](phien.md#writesessionremovevertex).*

```java 161
public boolean remove(Object id) {
    StoredElement old = context.locks().vertex(id);
    if (old == null) {
        return false;
    }
    if (!visibility.alive(old)) {
        context.rows().removeVertex(old);
        return false;
    }
    if (!visibility.readable(old.label())) {
        return false;
    }
    context.permissions().remove(old);
    context.rows().removeVertex(old);
    return true;
}
```

- **Dòng 166.** `if (!visibility.alive(old)) {`: Đỉnh đã hết hạn mà chưa dọn: tiện tay dọn luôn, nhưng trả về false vì với người dùng nó vốn không còn.
- **Dòng 173.** [`WritePermissions.remove`](#writepermissionsremove): Thứ đã hết hạn hoặc đang bị dọn thì ai cũng dọn hộ được.

### `VertexWriter.removeEdgesBefore`

Xóa trước một đợt cạnh của một đỉnh sắp bị xóa. Phải chắc là được xóa đỉnh thì mới đụng tới cạnh.

*Ai gọi: [`WriteSession.removeEdgesBefore`](phien.md#writesessionremoveedgesbefore).*

```java 179
public int removeEdgesBefore(Object id, int limit) {
    StoredElement vertex = context.locks().vertex(id);
    if (!visibility.visible(vertex)) {
        return 0;
    }
    context.permissions().remove(vertex);
    return context.rows().removeEdges(id, limit);
}
```

- **Dòng 185.** [`ElementRowWriter.removeEdges`](#elementrowwriterremoveedges): Xóa tối đa `limit` cạnh của một đỉnh, trả về số cạnh đã xóa.

### `VertexWriter.removeExpired`

Xóa đỉnh và mọi cạnh của nó nếu nó đã hết hạn. Có thể vừa có người ghi lại nên phải xem lại sau khi giữ lock.

*Ai gọi: [`WriteSession.removeExpiredVertex`](phien.md#writesessionremoveexpiredvertex).*

```java 189
public boolean removeExpired(Object id) {
    StoredElement old = context.locks().vertex(id);
    if (old == null || !old.expired(visibility.now())) {
        return false;
    }
    context.rows().removeVertex(old);
    return true;
}
```

- **Dòng 191.** `if (old == null || !old.expired(visibility.now())) {`: Từ lúc quét thấy hết hạn tới lúc giữ được khóa, có thể ai đó vừa ghi lại để gia hạn. Hỏi lại sau khi giữ khóa. Tên thói quen này: *double check*.

## `WriteContext.java`

*Record, 51 dòng, `graphdata/write/WriteContext.java`.*

Những gì mọi phần của một giao dịch ghi dùng chung.

Hộp đồ nghề của một lần ghi, như [`ReadContext`](doc.md#readcontextjava) của việc đọc. Lớp [`VertexWriter`](#vertexwriterjava) và [`EdgeWriter`](#edgewriterjava) cầm hộp này.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`ChangeRecorder`](bao-tri.md#changerecorderjava), [`ReadContext`](doc.md#readcontextjava), [`Label`](../schema/kieu.md#labeljava), [`StoreTransaction`](../store/kho.md#storetransactionjava).

### Khai báo

```java 10
public record WriteContext(
        StoreTransaction tx,
        ReadContext read,
        ElementLocks locks,
        WritePermissions permissions,
        PropertyValidator properties,
        PropertyMerger merger,
        EndpointValidator ends,
        ExpirationPolicy expiration,
        ElementRowWriter rows) {
```

- **Dòng 10.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `WriteContext.fresh`

Thuộc tính đầy đủ của một đỉnh hoặc cạnh mới.

- `label`: loại này theo những gì người ghi được xem
- `whole`: loại này với đủ mọi thuộc tính, là chính `label` nếu không bị giấu gì

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`VertexWriter.add`](#vertexwriteradd).*

```java 26
Map<String, Object> fresh(Label label, Label whole, Map<String, Object> written) {
    if (whole == label) {
        return written;
    }
    permissions.create(whole, read.full().defaults(whole));
    return properties.combine(whole, written, Map.of());
}
```

- **Dòng 27.** `if (whole == label) {`: Người này thấy đủ mọi thuộc tính thì không phải làm gì thêm.
- **Dòng 30.** [`WritePermissions.create`](#writepermissionscreate): Thứ mới tạo mà thiếu thuộc tính bắt buộc thì hỏng, còn người này lại không được điền thuộc tính đó. [`Schema.defaults`](../schema/kieu.md#schemadefaults): Giá trị mà đỉnh hoặc cạnh loại này được coi là có khi thiếu thuộc tính: tên thuộc tính → giá trị đúng kiểu.
- **Dòng 31.** `return properties.combine(whole, written, Map.of());`: Có thuộc tính bị giấu mà có giá trị mặc định thì điền giá trị mặc định vào.

### `WriteContext.of`

Lắp các bộ phận lại với nhau. Không dùng Spring ở đây, vì các đối tượng này sống đúng một giao dịch rồi bỏ, còn bean của Spring thì sống suốt đời chương trình.
Dựng một bộ đồ nghề cho **một** lần ghi. Các lớp nhỏ này phụ thuộc nhau theo thứ tự, nên tạo từ dưới lên.

- `recorder`: null là không ai cần biết đồ thị này đổi gì

*Ai gọi: [`WriteSession`](phien.md#writesession-tạo).*

```java 35
public static WriteContext of(StoreTransaction tx, ReadContext read, ChangeRecorder recorder) {
    ElementLocks locks = new ElementLocks(tx, read.full());
    WritePermissions permissions = new WritePermissions(read);
    PropertyValidator properties = new PropertyValidator(read.full());
    EndpointValidator ends = new EndpointValidator(tx, read);
    return new WriteContext(
            tx,
            read,
            locks,
            permissions,
            properties,
            new PropertyMerger(read.full(), read.schema(), properties),
            ends,
            new ExpirationPolicy(read.visibility().now()),
            new ElementRowWriter(tx, read, locks, permissions, properties, ends, recorder));
}
```

- **Dòng 36.** `new ElementLocks(tx, read.full())`: `full()` là cách nhìn không giấu gì. Khóa và kiểm trùng phải thấy cả những thứ người dùng không được xem.
- **Dòng 37.** `WritePermissions permissions = new WritePermissions(read);`: Còn quyền thì theo đúng người đang ghi.

## `WritePermissions.java`

*Lớp, 74 dòng, `graphdata/write/WritePermissions.java`.*

Người đang ghi được thêm, sửa, xóa loại nào.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`ElementVisibility`](doc.md#elementvisibilityjava), [`ReadContext`](doc.md#readcontextjava), [`StoredElement`](ma-hoa.md#storedelementjava), [`EdgeLabel`](../schema/kieu.md#edgelabeljava), [`Label`](../schema/kieu.md#labeljava), [`Schema`](../schema/kieu.md#schemajava).

### Khai báo

```java 16
public final class WritePermissions {
    private final Access access;
    private final Schema schema;
    private final ElementVisibility visibility;
```

- **Dòng 17.** `access`: [`Access`](../auth/hop-dong.md#accessjava). Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có.
- **Dòng 18.** `schema`: [`Schema`](../schema/kieu.md#schemajava). Toàn bộ khai báo của một đồ thị tại một phiên bản.
- **Dòng 19.** `visibility`: [`ElementVisibility`](doc.md#elementvisibilityjava). Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì.

### `WritePermissions (tạo)`

*Ai gọi: [`WriteContext.of`](#writecontextof).*

```java 21
WritePermissions(ReadContext read) {
    this.access = read.access();
    this.schema = read.schema();
    this.visibility = read.visibility();
}
```

### `WritePermissions.write`

- `values`: những thuộc tính sắp ghi

*Ai gọi: [`EdgeWriter.add`](#edgewriteradd), [`EdgeWriter.update`](#edgewriterupdate-2), [`VertexWriter.add`](#vertexwriteradd), [`VertexWriter.update`](#vertexwriterupdate-2), [`VertexWriter.writeOlap`](#vertexwriterwriteolap).*

```java 28
void write(Label label, Map<String, ?> values) {
    if (!allowed(Action.WRITE, label)) {
        throw forbidden("Bạn không có quyền ghi dữ liệu loại '%s'", label.name());
    }
    if (values == null) {
        return;
    }
    for (String name : schema.hidden(label)) {
        if (values.containsKey(name)) {
            throw forbidden(
                    "Bạn không được xem thuộc tính '%s' của loại '%s' nên không sửa được nó", name, label.name());
        }
    }
}
```

- **Dòng 29.** `if (!allowed(Action.WRITE, label)) {`: Trả về mã 403. Ở đây nói thẳng được vì người này đã thấy loại đó.
- **Dòng 35.** `for (String name : schema.hidden(label))`: Không thấy thì không được ghi. Nếu không, người ta gán thử từng giá trị để dò.

### `WritePermissions.create`

Thứ mới tạo mà thiếu thuộc tính bắt buộc thì hỏng, còn người này lại không được điền thuộc tính đó.

Loại có thuộc tính bắt buộc mà người này không được biết: họ không thể tạo ra một đỉnh hợp lệ, nên chặn từ đầu với lời giải thích.

*Ai gọi: [`WriteContext.fresh`](#writecontextfresh).*

```java 44
void create(Label whole, Map<String, Object> defaults) {
    for (String name : schema.hidden(whole)) {
        boolean lacking = whole.property(name)
                        .filter(property -> !property.nullable())
                        .isPresent()
                && !defaults.containsKey(name);
        if (lacking) {
            throw forbidden(
                    "Loại '%s' có thuộc tính bắt buộc mà bạn không được xem, nên bạn không thêm được",
                    whole.name());
        }
    }
}
```

- **Dòng 47.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.
- **Dòng 48.** `isPresent` của `Optional`: có giá trị không.

### `WritePermissions.remove`

Thứ đã hết hạn hoặc đang bị dọn thì ai cũng dọn hộ được.

*Ai gọi: [`EdgeWriter.remove`](#edgewriterremove), [`ElementRowWriter.removeEdge`](#elementrowwriterremoveedge), [`VertexWriter.remove`](#vertexwriterremove), [`VertexWriter.removeEdgesBefore`](#vertexwriterremoveedgesbefore).*

```java 59
void remove(StoredElement old) {
    if (!visibility.alive(old) || allowed(Action.DELETE, old.label())) {
        return;
    }
    throw visibility.readable(old.label())
            ? forbidden(
                    "Bạn không có quyền xóa dữ liệu loại '%s'", old.label().name())
            : forbidden("Đỉnh này còn nối với dữ liệu mà bạn không có quyền, nên không xóa được");
}
```

- **Dòng 60.** [`ElementVisibility.alive`](doc.md#elementvisibilityalive): Loại đang bị dọn, đã hết hạn, hoặc cạnh có một đầu đã hết hạn thì coi như không còn.
- **Dòng 63.** `throw visibility.readable(old.label())`: Hai câu lỗi khác nhau. Thứ không được xem thì chỉ nói "dữ liệu mà bạn không có quyền", không nói tên loại.

### `WritePermissions.allowed`

*Ai gọi: [`WritePermissions.write`](#writepermissionswrite), [`WritePermissions.remove`](#writepermissionsremove).*

```java 69
private boolean allowed(Action action, Label label) {
    return label instanceof EdgeLabel edge
            ? access.edge(action, edge.name(), edge.parentLabel())
            : access.vertex(action, label.name());
}
```

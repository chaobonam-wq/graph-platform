# Luật khi đổi cấu trúc

Thuộc module [`schema`](../schema.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`CommonRules.java`](#commonrulesjava) | Lớp | Luật mà thuộc tính, loại đỉnh, loại cạnh và chỉ mục đều theo: cách đặt tên và thông tin tự đặt. |
| [`DraftLabels.java`](#draftlabelsjava) | Lớp | Các loại đỉnh, loại cạnh đang có trong một bản nháp, kèm cách tra chúng. |
| [`IndexRules.java`](#indexrulesjava) | Lớp | Luật của một chỉ mục: kiểu nào dùng được với thuộc tính nào, và chỉ mục nào làm thay được chỉ mục khác. |
| [`LabelRules.java`](#labelrulesjava) | Lớp | Luật của một loại đỉnh hoặc loại cạnh mà chỉ cần biết những thuộc tính loại đó dùng. |
| [`LabelStyles.java`](#labelstylesjava) | Lớp | Hình thức của một loại khi vẽ lên màn hình: màu, cỡ, chữ hiện kèm. |
| [`PropertyRules.java`](#propertyrulesjava) | Lớp | Luật của một thuộc tính mà chỉ nhìn lời khai báo là biết đúng hay sai, không cần biết trong schema còn gì khác. |
| [`SchemaCounter.java`](#schemacounterjava) | Dòng của bảng SQL | Số hiệu đã cấp tới đâu trong một đồ thị. |
| [`SchemaDraft.java`](#schemadraftjava) | Lớp | Bản nháp của schema trong một lần đổi. |
| [`SchemaForms.java`](#schemaformsjava) | Lớp | Những gì người dùng gửi lên để khai báo. |
| [`SchemaTemplate.java`](#schematemplatejava) | Dòng của bảng SQL | Câu lệnh schema được lưu lại để dùng cho nhiều đồ thị trong cùng không gian. |

## `CommonRules.java`

*Lớp, 51 dòng, `schema/domain/CommonRules.java`.*

Luật mà thuộc tính, loại đỉnh, loại cạnh và chỉ mục đều theo: cách đặt tên và thông tin tự đặt.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 10
final class CommonRules {
    private static final int LONGEST_NAME = 128;
    private static final int LONGEST_USER_DATA = 10_000;
    private static final String NOT_IN_NAMES = "/\\%;,";

    private CommonRules() {}
```

- **Dòng 11.** `private static final int LONGEST`: Chặn kịch bản khổng lồ làm cạn bộ nhớ. `static final`: hằng số, cả lớp dùng chung một giá trị.

### `CommonRules.validName`

- `what`: thứ đang đặt tên, để viết vào câu báo lỗi

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey), [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 18
static String validName(String what, String name) {
    check(name != null && !name.isBlank(), "Chưa đặt tên cho %s", what);
    check(
            name.equals(name.strip()) && name.length() <= LONGEST_NAME,
            "Tên %s dài tối đa 128 ký tự, không có khoảng trắng ở hai đầu",
            what);
    boolean cleanCharacters =
            name.chars().noneMatch(c -> Character.isISOControl(c) || NOT_IN_NAMES.indexOf(c) >= 0);
    check(
            !name.startsWith("~") && cleanCharacters,
            "Tên %s không được bắt đầu bằng ~ và không được chứa / \\ %% ; hay dấu phẩy",
            what);
    return name;
}
```

- **Dòng 19.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false. `isBlank` của `String`: trống hoặc toàn dấu cách.
- **Dòng 21.** `strip` của `String`: bỏ dấu cách ở hai đầu.
- **Dòng 25.** `indexOf(c) >= 0`: Cấm dấu gạch chéo, phần trăm vì tên nằm trong địa chỉ web; cấm dấu phẩy, chấm phẩy vì tên nằm trong file CSV và danh sách. `chars` của `String`: đi qua từng ký tự. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.
- **Dòng 27.** `!name.startsWith("~")`: `~id`, `~label` là tên của hệ thống.

### `CommonRules.newUserData`

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey), [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 33
static Map<String, Object> newUserData(Map<String, Object> wanted) {
    return mergeUserData(Map.of(), wanted, List.of());
}
```

- **Dòng 34.** [`CommonRules.mergeUserData`](#commonrulesmergeuserdata): Ghép thông tin tự đặt: thêm hoặc thay những mục trong `added`, bỏ những mục trong `removed`. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null. `of` của `List`: danh sách ghi sẵn, không sửa được.

### `CommonRules.mergeUserData`

Ghép thông tin tự đặt: thêm hoặc thay những mục trong `added`, bỏ những mục trong `removed`.

*Ai gọi: [`CommonRules.newUserData`](#commonrulesnewuserdata), [`SchemaDraft.changePropertyKey`](#schemadraftchangepropertykey), [`SchemaDraft.changeLabel`](#schemadraftchangelabel).*

```java 38
static Map<String, Object> mergeUserData(
        Map<String, Object> base, Map<String, Object> added, List<String> removed) {
    Map<String, Object> all = new LinkedHashMap<>(base);
    if (added != null) {
        for (Map.Entry<String, Object> entry : added.entrySet()) {
            check(entry.getValue() != null, "Mục '%s' trong thông tin tự đặt chưa có giá trị", entry.getKey());
            all.put(entry.getKey(), entry.getValue());
        }
    }
    removed.forEach(all::remove);
    check(all.toString().length() <= LONGEST_USER_DATA, "Thông tin tự đặt dài quá %d ký tự", LONGEST_USER_DATA);
    return all;
}
```

- **Dòng 40.** `Map<String, Object> all = new LinkedHashMap<>(base);`: Chép ra bản mới rồi sửa, không đụng bản gốc.
- **Dòng 42.** `entrySet` của `Map`: đi qua từng cặp khóa và giá trị. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 47.** `removed.forEach(all::remove);`: Thêm trước, bớt sau. `forEach` của `Iterable`: làm một việc với từng phần tử. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

## `DraftLabels.java`

*Lớp, 149 dòng, `schema/domain/DraftLabels.java`.*

Các loại đỉnh, loại cạnh đang có trong một bản nháp, kèm cách tra chúng. Ở đây chỉ cất và tìm; được đổi gì hay không là việc của `SchemaDraft`.

Loại và chỉ mục là record nên không sửa tại chỗ được: mỗi lần đổi là `put` một bản mới đè lên bản cũ.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Schema`](kieu.md#schemajava), [`Status`](kieu.md#statusjava), [`VertexLabel`](kieu.md#vertexlabeljava).

### Khai báo

```java 24
final class DraftLabels {
    private final Map<String, VertexLabel> vertexLabels = new LinkedHashMap<>();
    private final Map<String, EdgeLabel> edgeLabels = new LinkedHashMap<>();
```

- **Dòng 25.** `vertexLabels`: bảng tra từ khóa ra giá trị. `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.

### `DraftLabels (tạo)`

*Ai gọi: [`SchemaDraft`](#schemadraft-tạo).*

```java 28
DraftLabels(Schema schema) {
    schema.everyVertexLabel().forEach(this::put);
    schema.everyEdgeLabel().forEach(this::put);
}
```

### `DraftLabels.vertexLabels`

*Ai gọi: [`SchemaDraft.schema`](#schemadraftschema), [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel).*

```java 33
Collection<VertexLabel> vertexLabels() {
    return vertexLabels.values();
}
```

### `DraftLabels.edgeLabels`

*Ai gọi: [`SchemaDraft.schema`](#schemadraftschema), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 37
Collection<EdgeLabel> edgeLabels() {
    return edgeLabels.values();
}
```

### `DraftLabels.vertexLabel`

- Trả về: null nếu không có, còn loại đang được dọn thì vẫn trả ra

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel).*

```java 42
VertexLabel vertexLabel(String name) {
    return vertexLabels.get(name);
}
```

### `DraftLabels.edgeLabel`

- Trả về: null nếu không có, còn loại đang được dọn thì vẫn trả ra

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.parentOf`](#schemadraftparentof).*

```java 47
EdgeLabel edgeLabel(String name) {
    return edgeLabels.get(name);
}
```

### `DraftLabels.hasVertexLabel`

*Ai gọi: [`SchemaDraft.hasVertexLabel`](#schemadrafthasvertexlabel).*

```java 51
boolean hasVertexLabel(String name) {
    VertexLabel label = vertexLabels.get(name);
    return label != null && isAlive(label);
}
```

### `DraftLabels.hasEdgeLabel`

*Ai gọi: [`SchemaDraft.hasEdgeLabel`](#schemadrafthasedgelabel).*

```java 56
boolean hasEdgeLabel(String name) {
    EdgeLabel label = edgeLabels.get(name);
    return label != null && isAlive(label);
}
```

### `DraftLabels.put`

*Ai gọi: [`DraftLabels`](#draftlabels-tạo), [`DraftLabels.setIndexStatus`](#draftlabelssetindexstatus), [`DraftLabels.dropIndex`](#draftlabelsdropindex), [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.changeLabel`](#schemadraftchangelabel) và 2 chỗ khác.*

```java 61
void put(Label label) {
    switch (label) {
        case VertexLabel vertex -> vertexLabels.put(vertex.name(), vertex);
        case EdgeLabel edge -> edgeLabels.put(edge.name(), edge);
    }
}
```

- **Dòng 62.** `switch (label)`: Không có `default` vì [`Label`](kieu.md#labeljava) là sealed: trình biên dịch biết chỉ có hai trường hợp. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.

### `DraftLabels.current`

Bản mới nhất của loại này.

*Ai gọi: [`SchemaDraft.changeLabel`](#schemadraftchangelabel), [`SchemaDraft.addIndex`](#schemadraftaddindex-2), [`SchemaDraft.removeIndexesCoveredBy`](#schemadraftremoveindexescoveredby).*

```java 69
Label current(Label label) {
    return label instanceof VertexLabel ? vertexLabels.get(label.name()) : edgeLabels.get(label.name());
}
```

- **Dòng 70.** `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.

### `DraftLabels.removeEdgeLabel`

*Ai gọi: [`SchemaDraft.removeEdgeLabel`](#schemadraftremoveedgelabel).*

```java 73
void removeEdgeLabel(String name) {
    edgeLabels.remove(name);
}
```

### `DraftLabels.dropDeleted`

Chỉ bỏ loại đang được dọn: tên cũ có thể đã được dùng lại cho một loại mới.

*Ai gọi: [`SchemaDraft.dropLabel`](#schemadraftdroplabel).*

```java 78
void dropDeleted(Label label) {
    Collection<? extends Label> all = label instanceof VertexLabel ? vertexLabels.values() : edgeLabels.values();
    all.removeIf(other -> other.id() == label.id() && !isAlive(other));
}
```

- **Dòng 80.** `removeIf` của `Collection`: bỏ mọi phần tử thỏa điều kiện. [`Label.id`](kieu.md#labeljava): Số hiệu ghi xuống RocksDB.

### `DraftLabels.labels`

*Ai gọi: [`DraftLabels.aliveLabels`](#draftlabelsalivelabels), [`DraftLabels.indexes`](#draftlabelsindexes), [`DraftLabels.usingProperty`](#draftlabelsusingproperty), [`DraftLabels.owningIndex`](#draftlabelsowningindex-2).*

```java 83
private Stream<Label> labels() {
    return Stream.concat(vertexLabels.values().stream(), edgeLabels.values().stream());
}
```

- **Dòng 84.** `concat` của `Stream`: nối hai dòng phần tử. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền.

### `DraftLabels.aliveLabels`

*Ai gọi: [`DraftLabels.owningIndex`](#draftlabelsowningindex), [`SchemaDraft.rebuildIndexesUsing`](#schemadraftrebuildindexesusing).*

```java 87
List<Label> aliveLabels() {
    return labels().filter(DraftLabels::isAlive).toList();
}
```

- **Dòng 88.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện.

### `DraftLabels.indexes`

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2), [`SchemaDraft.checkIndexNameIsFree`](#schemadraftcheckindexnameisfree), [`SchemaDraft.finishIndexBuild`](#schemadraftfinishindexbuild), [`SchemaDraft.hasIndex`](#schemadrafthasindex).*

```java 91
Stream<Index> indexes() {
    return labels().flatMap(label -> label.propertyIndexes().stream());
}
```

- **Dòng 92.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.

### `DraftLabels.usingProperty`

Một loại đang dùng thuộc tính này, kể cả loại đang được dọn.

*Ai gọi: [`SchemaDraft.removePropertyKey`](#schemadraftremovepropertykey), [`SchemaDraft.isPropertyKeyUsed`](#schemadraftispropertykeyused).*

```java 96
Optional<Label> usingProperty(String property) {
    return labels().filter(label -> label.property(property).isPresent()).findFirst();
}
```

- **Dòng 97.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `isPresent` của `Optional`: có giá trị không.

### `DraftLabels.linkedTo`

Một loại cạnh đang nối vào loại đỉnh này.

*Ai gọi: [`SchemaDraft.removeVertexLabel`](#schemadraftremovevertexlabel), [`SchemaDraft.isVertexLabelUsed`](#schemadraftisvertexlabelused).*

```java 101
Optional<EdgeLabel> linkedTo(String vertexLabel) {
    return edgeLabels.values().stream()
            .filter(DraftLabels::isAlive)
            .filter(edge -> vertexLabel.equals(edge.sourceLabel()) || vertexLabel.equals(edge.targetLabel()))
            .findFirst();
}
```

### `DraftLabels.owningIndex`

Loại có chỉ mục mang tên này.

*Ai gọi: [`SchemaDraft.rebuildIndex`](#schemadraftrebuildindex), [`SchemaDraft.removeIndex`](#schemadraftremoveindex).*

```java 109
Label owningIndex(String name) {
    for (Label label : aliveLabels()) {
        for (Index index : label.propertyIndexes()) {
            if (index.name().equals(name) && isAlive(index)) {
                return label;
            }
        }
    }
    throw missing("Không có chỉ mục '%s'", name);
}
```

### `DraftLabels.owningIndex (2)`

*Ai gọi: [`DraftLabels.setIndexStatus`](#draftlabelssetindexstatus), [`DraftLabels.dropIndex`](#draftlabelsdropindex).*

```java 120
private Optional<Label> owningIndex(long id) {
    return labels().filter(label -> label.index(id).isPresent()).findFirst();
}
```

### `DraftLabels.setIndexStatus`

*Ai gọi: [`SchemaDraft.rebuildIndexes`](#schemadraftrebuildindexes), [`SchemaDraft.finishIndexBuild`](#schemadraftfinishindexbuild), [`SchemaDraft.removeIndex`](#schemadraftremoveindex-2).*

```java 124
void setIndexStatus(long id, Status status) {
    owningIndex(id).ifPresent(label -> {
        List<Index> changed = label.propertyIndexes().stream()
                .map(index -> index.id() == id ? index.with(status) : index)
                .toList();
        put(label.with(changed));
    });
}
```

- **Dòng 125.** `ifPresent` của `Optional`: có thì làm, không có thì thôi. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 127.** `map` của `Stream`: đổi từng phần tử thành thứ khác.

### `DraftLabels.dropIndex`

*Ai gọi: [`SchemaDraft.dropIndex`](#schemadraftdropindex).*

```java 133
void dropIndex(long id) {
    owningIndex(id).ifPresent(label -> {
        List<Index> rest = label.propertyIndexes().stream()
                .filter(index -> index.id() != id)
                .toList();
        put(label.with(rest));
    });
}
```

### `DraftLabels.isAlive`

*Ai gọi: [`DraftLabels.hasVertexLabel`](#draftlabelshasvertexlabel), [`DraftLabels.hasEdgeLabel`](#draftlabelshasedgelabel), [`DraftLabels.dropDeleted`](#draftlabelsdropdeleted), [`DraftLabels.aliveLabels`](#draftlabelsalivelabels), [`DraftLabels.linkedTo`](#draftlabelslinkedto), [`SchemaDraft.removePropertyKey`](#schemadraftremovepropertykey) và 1 chỗ khác.*

```java 142
static boolean isAlive(Label label) {
    return label.status() != Status.DELETING;
}
```

### `DraftLabels.isAlive (2)`

*Ai gọi: [`DraftLabels.owningIndex`](#draftlabelsowningindex), [`SchemaDraft.rebuildIndexesUsing`](#schemadraftrebuildindexesusing), [`SchemaDraft.checkIndexNameIsFree`](#schemadraftcheckindexnameisfree), [`SchemaDraft.removeIndexesCoveredBy`](#schemadraftremoveindexescoveredby), [`SchemaDraft.removeIndex`](#schemadraftremoveindex-2), [`SchemaDraft.hasIndex`](#schemadrafthasindex).*

```java 146
static boolean isAlive(Index index) {
    return index.status() != Status.DELETING;
}
```

## `IndexRules.java`

*Lớp, 86 dòng, `schema/domain/IndexRules.java`.*

Luật của một chỉ mục: kiểu nào dùng được với thuộc tính nào, và chỉ mục nào làm thay được chỉ mục khác.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`SchemaForms.IndexForm`](#schemaformsjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Property`](kieu.md#propertyjava), [`PropertyKey.DataType`](kieu.md#propertykeyjava).

### Khai báo

```java 16
final class IndexRules {
    private IndexRules() {}
```

### `IndexRules.checkForm`

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 19
static void checkForm(Label label, IndexForm form) {
    String name = form.name();
    List<String> fields = form.fields();
    check(form.type() != null, "Chưa chọn kiểu cho chỉ mục '%s'", name);
    check(!isParent(label), "Loại cha không có chỉ mục");
    check(!fields.isEmpty(), "Chỉ mục '%s' chưa có thuộc tính nào", name);
    check(new HashSet<>(fields).size() == fields.size(), "Chỉ mục '%s' có thuộc tính bị lặp", name);
    List<Property> properties =
            fields.stream().map(field -> propertyOf(label, field)).toList();
    check(
            properties.stream().noneMatch(property -> property.dataType() == DataType.BLOB),
            "Chỉ mục '%s' không dùng được thuộc tính kiểu BLOB",
            name);
    checkFieldsFitType(form, properties);
}
```

- **Dòng 22.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 29.** `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `IndexRules.propertyOf`

*Ai gọi: [`IndexRules.checkForm`](#indexrulescheckform).*

```java 35
private static Property propertyOf(Label label, String field) {
    return label.property(field).orElseThrow(() -> bad("Loại '%s' không có thuộc tính '%s'", label.name(), field));
}
```

- **Dòng 36.** `orElseThrow` của `Optional`: có thì lấy ra, không có thì ném lỗi.

### `IndexRules.checkFieldsFitType`

*Ai gọi: [`IndexRules.checkForm`](#indexrulescheckform).*

```java 39
private static void checkFieldsFitType(IndexForm form, List<Property> properties) {
    String name = form.name();
    int count = properties.size();
    boolean single = properties.stream().allMatch(Property::single);
    DataType last = properties.getLast().dataType();
    switch (form.type()) {
        case SECONDARY ->
            check(single || count == 1, "Chỉ mục '%s': thuộc tính nhiều giá trị phải đứng một mình", name);
        case RANGE ->
            check(
                    count == 1 && single && last.ordered(),
                    "Chỉ mục khoảng '%s' cần đúng một thuộc tính số hoặc ngày, có một giá trị",
                    name);
        case SHARD ->
            check(
                    count > 1 && single && last.ordered(),
                    "Chỉ mục ghép '%s' cần từ hai thuộc tính một giá trị, thuộc tính cuối là số hoặc ngày",
                    name);
        case SEARCH ->
            check(
                    count == 1 && last == DataType.TEXT,
                    "Chỉ mục tìm chữ '%s' cần đúng một thuộc tính kiểu TEXT",
                    name);
        case UNIQUE -> check(single, "Chỉ mục duy nhất '%s' chỉ dùng được thuộc tính một giá trị", name);
    }
}
```

- **Dòng 42.** `allMatch` của `Stream`: có phải tất cả đều thỏa không.
- **Dòng 43.** `getLast` của `List`: phần tử cuối.
- **Dòng 44.** `switch (form.type())`: Mỗi kiểu chỉ mục một luật, viết cạnh nhau nên đọc như một bảng.
- **Dòng 49.** [`PropertyKey.DataType.ordered`](kieu.md#propertykeydatatypeordered): Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".

### `IndexRules.covers`

Chỉ mục `wide` trả lời được mọi câu hỏi mà chỉ mục `narrow` trả lời. Tìm theo mấy thuộc tính đầu của một chỉ mục thì vẫn dùng được nó.

*Ai gọi: [`SchemaDraft.removeIndexesCoveredBy`](#schemadraftremoveindexescoveredby).*

```java 70
static boolean covers(Index.Type wide, List<String> wideFields, Index.Type narrow, List<String> narrowFields) {
    boolean startsWithNarrow = narrowFields.size() <= wideFields.size()
            && wideFields.subList(0, narrowFields.size()).equals(narrowFields);
    return switch (narrow) {
        case SECONDARY ->
            startsWithNarrow
                    && (wide == Index.Type.SECONDARY || wide == Index.Type.RANGE || wide == Index.Type.SHARD);
        case RANGE, SHARD, SEARCH -> startsWithNarrow && wide == narrow;
        // Ở đây là một lời cam kết chứ không phải để tìm: tên đã không trùng thì tên kèm tuổi cũng không trùng.
        case UNIQUE -> wide == narrow && narrowFields.containsAll(wideFields);
    };
}
```

- **Dòng 72.** `subList` của `List`: một khúc của danh sách, chưa chép ra.

### `IndexRules.isParent`

*Ai gọi: [`IndexRules.checkForm`](#indexrulescheckform), [`SchemaDraft.parentOf`](#schemadraftparentof), [`SchemaDraft.removeEdgeLabels`](#schemadraftremoveedgelabels), [`SchemaDraft.removeEdgeLabel`](#schemadraftremoveedgelabel), [`SchemaDraft.withAppendedProperties`](#schemadraftwithappendedproperties).*

```java 83
static boolean isParent(Label label) {
    return label instanceof EdgeLabel edge && edge.edgelabelType() == EdgeLabel.Type.PARENT;
}
```

- **Dòng 84.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

## `LabelRules.java`

*Lớp, 82 dòng, `schema/domain/LabelRules.java`.*

Luật của một loại đỉnh hoặc loại cạnh mà chỉ cần biết những thuộc tính loại đó dùng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `HashSet` (tập hợp không trùng, không giữ thứ tự), `List` (danh sách có thứ tự).

**Dùng của dự án:** [`SchemaForms.EdgeForm`](#schemaformsjava), [`SchemaForms.VertexForm`](#schemaformsjava), [`Property`](kieu.md#propertyjava), [`PropertyKey.DataType`](kieu.md#propertykeyjava), [`VertexLabel.IdStrategy`](kieu.md#vertexlabeljava).

### Khai báo

```java 15
final class LabelRules {
    private LabelRules() {}
```

### `LabelRules.checkPrimaryKeys`

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel).*

```java 18
static void checkPrimaryKeys(VertexForm form, List<Property> properties) {
    String name = form.name();
    List<String> keys = form.primaryKeys();
    check(form.idStrategy() != null, "Chưa chọn cách đặt ID cho loại đỉnh '%s'", name);
    if (form.idStrategy() == IdStrategy.PRIMARY_KEY) {
        check(!keys.isEmpty(), "Loại đỉnh '%s' đặt ID theo khóa chính nên phải có ít nhất một khóa chính", name);
        checkKeys("Khóa chính", keys, properties);
    } else {
        check(keys.isEmpty(), "Loại đỉnh '%s' không đặt ID theo khóa chính nên không có khóa chính", name);
    }
}
```

- **Dòng 21.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.
- **Dòng 24.** [`LabelRules.checkKeys`](#labelrulescheckkeys): Khóa chính và khóa sắp xếp được ghép vào ID, nên phải luôn có và chỉ có một giá trị.

### `LabelRules.checkSortKeys`

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 30
static void checkSortKeys(EdgeForm form, List<Property> properties) {
    String name = form.name();
    List<String> keys = form.sortKeys();
    if (form.linkMultiTimes()) {
        check(!keys.isEmpty(), "Muốn nối nhiều lần giữa hai đỉnh thì loại cạnh '%s' phải có khóa sắp xếp", name);
        checkKeys("Khóa sắp xếp", keys, properties);
    } else {
        check(keys.isEmpty(), "Loại cạnh '%s' chỉ nối một lần nên không có khóa sắp xếp", name);
    }
}
```

### `LabelRules.checkParentIsBare`

Loại cha chỉ là cái tên chung cho các loại con, nên không mang gì của riêng mình.

*Ai gọi: [`SchemaDraft.checkEnds`](#schemadraftcheckends).*

```java 42
static void checkParentIsBare(EdgeForm form) {
    boolean noEnds = form.sourceLabel() == null && form.targetLabel() == null;
    boolean noFields = form.properties().isEmpty()
            && form.sortKeys().isEmpty()
            && form.propertyIndexes().isEmpty();
    check(
            noEnds && noFields && !form.linkMultiTimes() && form.ttl() == 0,
            "Loại cha '%s' chỉ để gom các loại con, không có đầu, thuộc tính hay chỉ mục",
            form.name());
}
```

### `LabelRules.checkKeys`

Khóa chính và khóa sắp xếp được ghép vào ID, nên phải luôn có và chỉ có một giá trị.

Khóa chính và khóa sắp xếp có cùng luật, nên kiểm chung. `what` là tên để ghép vào câu báo lỗi.

*Ai gọi: [`LabelRules.checkPrimaryKeys`](#labelrulescheckprimarykeys), [`LabelRules.checkSortKeys`](#labelruleschecksortkeys).*

```java 54
private static void checkKeys(String what, List<String> keys, List<Property> properties) {
    check(new HashSet<>(keys).size() == keys.size(), "%s bị lặp", what);
    for (String key : keys) {
        Property property = properties.stream()
                .filter(candidate -> candidate.name().equals(key))
                .findFirst()
                .orElseThrow(() -> bad("%s '%s' không nằm trong các thuộc tính của loại này", what, key));
        check(!property.nullable(), "%s '%s' phải là thuộc tính bắt buộc", what, key);
        check(
                property.single() && property.dataType() != DataType.BLOB,
                "%s '%s' phải là thuộc tính một giá trị và không phải BLOB",
                what,
                key);
    }
}
```

- **Dòng 55.** `new HashSet<>(keys).size() == keys.size()`: Bỏ vào tập hợp thì phần trùng mất đi. Số lượng khác nhau là có trùng.
- **Dòng 61.** `check(!property.nullable()`: Khóa mà trống thì không biết là ai.
- **Dòng 63.** `property.dataType() != DataType.BLOB`: Khóa nằm trong tên của mỗi dòng trên đĩa, nên phải ngắn và so sánh được.

### `LabelRules.checkTtl`

- `startTime`: tên thuộc tính ngày làm mốc tính thời hạn, hoặc null nếu tính từ lúc ghi

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.changeLabel`](#schemadraftchangelabel).*

```java 71
static void checkTtl(long ttl, String startTime, List<Property> properties) {
    check(ttl >= 0, "Thời hạn sống không được là số âm");
    if (startTime == null) {
        return;
    }
    check(ttl > 0, "Có mốc tính thời hạn thì phải có thời hạn");
    boolean isDate = properties.stream()
            .filter(property -> property.name().equals(startTime))
            .anyMatch(property -> property.dataType() == DataType.DATE && property.single());
    check(isDate, "Mốc tính thời hạn '%s' phải là thuộc tính kiểu DATE, một giá trị, của loại này", startTime);
}
```

- **Dòng 79.** `anyMatch` của `Stream`: có phần tử nào thỏa không, gặp một là dừng.

## `LabelStyles.java`

*Lớp, 60 dòng, `schema/domain/LabelStyles.java`.*

Hình thức của một loại khi vẽ lên màn hình: màu, cỡ, chữ hiện kèm. Không khai báo thì lấy những giá trị ở đây.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 10
final class LabelStyles {
    private static final int LONGEST = 4000;
    /**
     * Màu cho loại chưa chọn màu, lấy lần lượt. Cùng bảng với giao diện (palette.ts), người mù màu vẫn phân biệt được.
     */
    private static final List<String> COLORS = List.of(
            "#0a9aa6", "#ee7d1b", "#7857d6", "#0b7f3f", "#f0567a", "#2f74e0", "#c98a00", "#c04ea6", "#5aa82e",
            "#b3372f");

    private LabelStyles() {}
```

- **Dòng 15.** `private static final List<String> COLORS`: Mười màu lấy lần lượt cho loại mới. Người dùng tạo đồ thị xong nhìn hình là phân biệt được ngay, chưa cần chọn màu.

### `LabelStyles.ofVertex`

- `primaryKeys`: có khóa chính thì hiện khóa chính, vì đọc dễ hơn ID

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel).*

```java 22
static Map<String, Object> ofVertex(long labelId, List<String> primaryKeys, Map<String, Object> wanted) {
    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put("icon", "");
    defaults.put("color", colorOf(labelId));
    defaults.put("size", "NORMAL");
    defaults.put("display_fields", primaryKeys.isEmpty() ? List.of("~id") : List.copyOf(primaryKeys));
    defaults.put("join_symbols", List.of("-"));
    return merge(defaults, wanted);
}
```

- **Dòng 27.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.
- **Dòng 29.** [`LabelStyles.merge`](#labelstylesmerge): Mục nào trong `wanted` là null thì giữ nguyên như `base`.

### `LabelStyles.ofEdge`

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 32
static Map<String, Object> ofEdge(long labelId, Map<String, Object> wanted) {
    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put("color", colorOf(labelId));
    defaults.put("with_arrow", true);
    defaults.put("line_type", "SOLID");
    defaults.put("thickness", "NORMAL");
    defaults.put("display_fields", List.of("~id"));
    defaults.put("join_symbols", List.of("-"));
    return merge(defaults, wanted);
}
```

### `LabelStyles.merge`

Mục nào trong `wanted` là null thì giữ nguyên như `base`.

*Ai gọi: [`LabelStyles.ofVertex`](#labelstylesofvertex), [`LabelStyles.ofEdge`](#labelstylesofedge), [`SchemaDraft.changeLabel`](#schemadraftchangelabel).*

```java 44
static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> wanted) {
    Map<String, Object> style = new LinkedHashMap<>(base);
    if (wanted != null) {
        for (Map.Entry<String, Object> entry : wanted.entrySet()) {
            if (entry.getValue() != null) {
                style.put(entry.getKey(), entry.getValue());
            }
        }
    }
    check(style.toString().length() <= LONGEST, "Phần hình thức quá dài");
    return style;
}
```

- **Dòng 53.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `LabelStyles.colorOf`

*Ai gọi: [`LabelStyles.ofVertex`](#labelstylesofvertex), [`LabelStyles.ofEdge`](#labelstylesofedge).*

```java 57
private static String colorOf(long labelId) {
    return COLORS.get((int) ((labelId - 1) % COLORS.size()));
}
```

## `PropertyRules.java`

*Lớp, 83 dòng, `schema/domain/PropertyRules.java`.*

Luật của một thuộc tính mà chỉ nhìn lời khai báo là biết đúng hay sai, không cần biết trong schema còn gì khác.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`SchemaForms.PropertyForm`](#schemaformsjava), [`Property`](kieu.md#propertyjava), [`PropertyKey`](kieu.md#propertykeyjava), [`PropertyKey.AggregateType`](kieu.md#propertykeyjava), [`PropertyKey.Cardinality`](kieu.md#propertykeyjava), [`PropertyKey.DataType`](kieu.md#propertykeyjava), [`PropertyKey.WriteType`](kieu.md#propertykeyjava), [`Values`](kieu.md#valuesjava).

### Khai báo

```java 16
final class PropertyRules {
    private PropertyRules() {}
```

### `PropertyRules.checkForm`

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey).*

```java 19
static void checkForm(PropertyForm form) {
    checkAggregate(form);
    checkOlap(form);
    checkDefaultValue(form.name(), form.dataType(), form.cardinality(), form.userData());
}
```

- **Dòng 20.** [`PropertyRules.checkAggregate`](#propertyrulescheckaggregate): Cách gộp giá trị phải hợp với kiểu dữ liệu và với số giá trị được chứa.
- **Dòng 22.** [`PropertyRules.checkDefaultValue`](#propertyrulescheckdefaultvalue): Giá trị mặc định sai kiểu thì báo ngay lúc khai báo, chứ không đợi tới lúc đọc đỉnh.

### `PropertyRules.checkAggregate`

Cách gộp giá trị phải hợp với kiểu dữ liệu và với số giá trị được chứa.

*Ai gọi: [`PropertyRules.checkForm`](#propertyrulescheckform).*

```java 26
private static void checkAggregate(PropertyForm form) {
    AggregateType aggregate = form.aggregateType();
    if (aggregate == null || aggregate == AggregateType.NONE) {
        return;
    }
    DataType type = form.dataType();
    Cardinality needed = switch (aggregate) {
        case SET -> Cardinality.SET;
        case LIST -> Cardinality.LIST;
        default -> Cardinality.SINGLE;
    };
    boolean typeFits = switch (aggregate) {
        case MAX, MIN -> type.ordered();
        case SUM -> type.number();
        default -> true;
    };
    check(
            form.cardinality() == needed && typeFits,
            "Thuộc tính '%s' kiểu %s không gộp theo cách %s được",
            form.name(),
            type,
            aggregate);
}
```

- **Dòng 38.** [`PropertyKey.DataType.ordered`](kieu.md#propertykeydatatypeordered): Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".
- **Dòng 42.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `PropertyRules.checkOlap`

*Thuộc tính OLAP* là chỗ để thuật toán ghi kết quả, như điểm PageRank. Nó không thuộc loại đỉnh nào nên nhiều thứ không áp dụng được.

*Ai gọi: [`PropertyRules.checkForm`](#propertyrulescheckform).*

```java 50
private static void checkOlap(PropertyForm form) {
    if (form.writeType() == WriteType.OLTP) {
        return;
    }
    String name = form.name();
    check(
            form.aggregateType() == null || form.aggregateType() == AggregateType.NONE,
            "Thuộc tính OLAP '%s' không gộp giá trị được",
            name);
    check(
            form.userData() == null || !form.userData().containsKey(PropertyKey.DEFAULT),
            "Thuộc tính OLAP '%s' không có giá trị mặc định",
            name);
    check(
            form.writeType() != WriteType.OLAP_RANGE || form.dataType().ordered(),
            "Thuộc tính '%s' kiểu %s không có thứ tự lớn nhỏ, không tìm theo khoảng được",
            name,
            form.dataType());
    boolean indexable = form.cardinality() == Cardinality.SINGLE && form.dataType() != DataType.BLOB;
    check(
            form.writeType() == WriteType.OLAP_COMMON || indexable,
            "Thuộc tính '%s' có nhiều giá trị hoặc là dữ liệu nhị phân thì chỉ khai báo kiểu OLAP_COMMON được",
            name);
}
```

- **Dòng 51.** `if (form.writeType() == WriteType.OLTP) {`: Thuộc tính thường thì không có gì phải kiểm ở đây.
- **Dòng 64.** `form.dataType().ordered()`: Tìm theo khoảng cần biết cái nào lớn hơn cái nào.

### `PropertyRules.checkDefaultValue`

Giá trị mặc định sai kiểu thì báo ngay lúc khai báo, chứ không đợi tới lúc đọc đỉnh.

*Ai gọi: [`PropertyRules.checkForm`](#propertyrulescheckform), [`SchemaDraft.changePropertyKey`](#schemadraftchangepropertykey).*

```java 76
static void checkDefaultValue(String name, DataType type, Cardinality cardinality, Map<String, Object> userData) {
    if (userData == null) {
        return;
    }
    Property property = new Property(name, true, type, cardinality);
    Values.parse(property, userData.get(PropertyKey.DEFAULT));
}
```

- **Dòng 81.** [`Values.parse`](kieu.md#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.

## `SchemaCounter.java`

*Dòng của bảng SQL, 28 dòng, `schema/domain/SchemaCounter.java`.*

Số hiệu đã cấp tới đâu trong một đồ thị.

### Khai báo

```java 7
@Table
public record SchemaCounter(@Id Long graphId, long property, long vertexLabel, long edgeLabel, long indexLabel) {
```

- **Dòng 7.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `schema_counter`.
- **Dòng 8.** `long property, long vertexLabel`: Bốn dãy số riêng. Loại đỉnh số 3 và loại cạnh số 3 là hai thứ khác nhau, nên ở kho chúng nằm ở hai vùng khác nhau. `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`. [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số.

### `SchemaCounter.of`

*Ai gọi: [`SchemaStorage.insertCopy`](dich-vu.md#schemastorageinsertcopy), [`SchemaStorage.replaceAll`](dich-vu.md#schemastoragereplaceall).*

```java 9
public SchemaCounter of(long graph) {
    return new SchemaCounter(graph, property, vertexLabel, edgeLabel, indexLabel);
}
```

### `SchemaCounter.usedProperty`

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey).*

```java 13
public SchemaCounter usedProperty(long id) {
    return new SchemaCounter(graphId, Math.max(property, id), vertexLabel, edgeLabel, indexLabel);
}
```

- **Dòng 14.** `Math.max(property, id)`: Chỉ tăng, không bao giờ giảm. `max` của `Math`: lấy số lớn hơn.

### `SchemaCounter.usedVertexLabel`

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel).*

```java 17
public SchemaCounter usedVertexLabel(long id) {
    return new SchemaCounter(graphId, property, Math.max(vertexLabel, id), edgeLabel, indexLabel);
}
```

### `SchemaCounter.usedEdgeLabel`

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 21
public SchemaCounter usedEdgeLabel(long id) {
    return new SchemaCounter(graphId, property, vertexLabel, Math.max(edgeLabel, id), indexLabel);
}
```

### `SchemaCounter.usedIndexLabel`

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 25
public SchemaCounter usedIndexLabel(long id) {
    return new SchemaCounter(graphId, property, vertexLabel, edgeLabel, Math.max(indexLabel, id));
}
```

## `SchemaDraft.java`

*Lớp, 531 dòng, `schema/domain/SchemaDraft.java`.*

Bản nháp của schema trong một lần đổi. Lớp này không biết SQL: tầng `application` đọc schema ra thành bản nháp, gọi các hàm ở đây để sửa, rồi lưu lại những phần đã khác.

Bản nháp là nơi duy nhất giữ trạng thái: các khai báo, bộ đếm số hiệu và những việc cần báo cho miền khác. Luật nào không cần trạng thái ấy thì nằm ở `PropertyRules`, `LabelRules`, `IndexRules`, `CommonRules`.

**File quan trọng nhất của module.** Mọi câu "được" và "không được" về schema nằm ở đây.

Tên cho cách làm này: *Aggregate Root* trong Domain-Driven Design. Muốn đổi một loại hay một chỉ mục đều phải qua đối tượng này, không ai sửa lẻ từng mảnh, nên các luật chéo ("chỉ mục phải dùng thuộc tính có trong loại") luôn được kiểm.

Lớp này không có annotation Spring nào, không đụng SQL. Vì vậy `SchemaDraftTest` thử hàng trăm trường hợp trong một giây.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ), `ChronoUnit` (đơn vị: ngày, giờ, giây).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn).
- Xử lý theo dòng: `LongStream` (dòng số nguyên lớn), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Graph`](../catalog/hop-dong.md#graphjava), [`SchemaForms.ChangeForm`](#schemaformsjava), [`SchemaForms.ChangePropertyForm`](#schemaformsjava), [`SchemaForms.EdgeForm`](#schemaformsjava), [`SchemaForms.IndexForm`](#schemaformsjava), [`SchemaForms.PropertyForm`](#schemaformsjava), [`SchemaForms.UseForm`](#schemaformsjava), [`SchemaForms.VertexForm`](#schemaformsjava), [`IndexAdded`](hop-dong.md#indexaddedjava), [`IndexRemoved`](hop-dong.md#indexremovedjava), [`LabelRemoved`](hop-dong.md#labelremovedjava), [`OlapCleared`](hop-dong.md#olapclearedjava), [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`Label`](kieu.md#labeljava), [`Property`](kieu.md#propertyjava), [`PropertyKey`](kieu.md#propertykeyjava), [`PropertyKey.WriteType`](kieu.md#propertykeyjava), [`Schema`](kieu.md#schemajava), [`Status`](kieu.md#statusjava), [`VertexLabel`](kieu.md#vertexlabeljava).

### Khai báo

```java 47
public final class SchemaDraft {
    private final Graph graph;
    /** Schema trước lần đổi này, để biết loại nào vừa mới tạo. */
    private final Schema before;

    private final LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    private final Map<String, PropertyKey> properties = new LinkedHashMap<>();
    private final DraftLabels labels;
    private final List<Object> events = new ArrayList<>();
    private SchemaCounter counter;
```

- **Dòng 48.** `graph`: [`Graph`](../catalog/hop-dong.md#graphjava).
- **Dòng 52.** `now`: ngày và giờ, không có múi giờ. `truncatedTo` của `LocalDateTime`: cắt bỏ phần nhỏ hơn đơn vị này. `now` của `LocalDateTime`: giờ hiện tại của máy chủ.
- **Dòng 53.** `properties`: bảng tra từ khóa ra giá trị.
- **Dòng 54.** `labels`: [`DraftLabels`](#draftlabelsjava). Các loại đỉnh, loại cạnh đang có trong một bản nháp, kèm cách tra chúng.
- **Dòng 55.** `private final List<Object> events`: Gom tin lại, chưa phát. [`SchemaService.change`](dich-vu.md#schemaservicechange) chỉ phát sau khi đã lưu xong. Nếu phát ngay mà sau đó gặp lỗi thì người nghe đã làm một việc không có thật.
- **Dòng 56.** `counter`: [`SchemaCounter`](#schemacounterjava). Số hiệu đã cấp tới đâu trong một đồ thị.

### `SchemaDraft (tạo)`

*Ai gọi: [`SchemaService.usedPropertyKeys`](dich-vu.md#schemaserviceusedpropertykeys), [`SchemaService.usedVertexLabels`](dich-vu.md#schemaserviceusedvertexlabels), [`SchemaService.check`](dich-vu.md#schemaservicecheck), [`SchemaService.change`](dich-vu.md#schemaservicechange), [`SchemaTemplateService.checked`](dich-vu.md#schematemplateservicechecked). Kiểm thử gọi thẳng: `SplitterTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 58
public SchemaDraft(Graph graph, Schema before, SchemaCounter counter) {
    this.graph = graph;
    this.before = before;
    this.counter = counter;
    this.labels = new DraftLabels(before);
    before.properties().forEach(key -> properties.put(key.name(), key));
}
```

- **Dòng 59.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.

### `SchemaDraft.schema`

*Ai gọi: [`SchemaService.change`](dich-vu.md#schemaservicechange), [`SchemaDraft.clearPropertyKey`](#schemadraftclearpropertykey), [`SchemaDraft.changeVertexLabel`](#schemadraftchangevertexlabel), [`SchemaDraft.removeVertexLabel`](#schemadraftremovevertexlabel), [`SchemaDraft.changeEdgeLabel`](#schemadraftchangeedgelabel), [`SchemaDraft.removeEdgeLabels`](#schemadraftremoveedgelabels) và 2 chỗ khác. Kiểm thử gọi thẳng: `SplitterTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 68
public Schema schema() {
    return new Schema(graph.version(), properties.values(), labels.vertexLabels(), labels.edgeLabels());
}
```

### `SchemaDraft.counter`

*Ai gọi: [`SchemaService.change`](dich-vu.md#schemaservicechange). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 72
public SchemaCounter counter() {
    return counter;
}
```

### `SchemaDraft.events`

Những việc cần báo cho miền khác sau khi lưu.

*Ai gọi: [`SchemaService.change`](dich-vu.md#schemaservicechange). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 77
public List<Object> events() {
    return events;
}
```

### `SchemaDraft.addPropertyKey`

*Ai gọi: [`SchemaService.addPropertyKey`](dich-vu.md#schemaserviceaddpropertykey), [`SchemaScript.create`](kich-ban.md#schemascriptcreate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 83
public void addPropertyKey(PropertyForm form) {
    String name = CommonRules.validName("thuộc tính", form.name());
    if (hasPropertyKey(name)) {
        throw conflict("Đã có thuộc tính '%s'", name);
    }
    PropertyRules.checkForm(form);
    long id = nextId(counter.property(), properties.values().stream().mapToLong(PropertyKey::id));
    counter = counter.usedProperty(id);
    PropertyKey added = new PropertyKey(
            id,
            name,
            form.dataType(),
            form.cardinality(),
            form.aggregateType(),
            form.writeType(),
            CommonRules.newUserData(form.userData()),
            now);
    properties.put(name, added);
}
```

- **Dòng 89.** `mapToLong` của `Stream`: đổi từng phần tử thành số, để cộng được.
- **Dòng 91.** [`PropertyKey`](kieu.md#propertykey-tạo): Khai báo lưu từ bản trước không có ba phần này.

### `SchemaDraft.changePropertyKey`

*Ai gọi: [`SchemaService.changePropertyKey`](dich-vu.md#schemaservicechangepropertykey), [`SchemaScript.append`](kich-ban.md#schemascriptappend), [`SchemaScript.eliminate`](kich-ban.md#schemascripteliminate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 103
public void changePropertyKey(String name, ChangePropertyForm form) {
    PropertyKey old = properties.get(name);
    if (old == null) {
        throw missing("Chưa khai báo thuộc tính '%s'", name);
    }
    PropertyRules.checkDefaultValue(name, old.dataType(), old.cardinality(), form.userData());
    PropertyKey changed =
            old.with(CommonRules.mergeUserData(old.userData(), form.userData(), form.removeUserData()));
    properties.put(name, changed);
    if (!Objects.equals(old.defaultValue(), changed.defaultValue())) {
        rebuildIndexesUsing(name);
    }
}
```

- **Dòng 108.** [`PropertyRules.checkDefaultValue`](#propertyrulescheckdefaultvalue): Giá trị mặc định sai kiểu thì báo ngay lúc khai báo, chứ không đợi tới lúc đọc đỉnh.
- **Dòng 110.** [`CommonRules.mergeUserData`](#commonrulesmergeuserdata): Ghép thông tin tự đặt: thêm hoặc thay những mục trong `added`, bỏ những mục trong `removed`.
- **Dòng 112.** Chỉ sửa ghi chú thì xong ở đây. Đổi giá trị mặc định mới phải dựng lại chỉ mục.
- **Dòng 113.** [`SchemaDraft.rebuildIndexesUsing`](#schemadraftrebuildindexesusing): Đỉnh, cạnh thiếu thuộc tính này vừa đổi giá trị mặc định, nên phải dựng lại chỉ mục thì tìm mới ra chúng.

### `SchemaDraft.rebuildIndexesUsing`

Đỉnh, cạnh thiếu thuộc tính này vừa đổi giá trị mặc định, nên phải dựng lại chỉ mục thì tìm mới ra chúng.

*Ai gọi: [`SchemaDraft.changePropertyKey`](#schemadraftchangepropertykey).*

```java 118
private void rebuildIndexesUsing(String propertyKey) {
    for (Label label : labels.aliveLabels()) {
        List<Index> affected = label.propertyIndexes().stream()
                .filter(DraftLabels::isAlive)
                .filter(index -> index.fields().contains(propertyKey))
                .toList();
        rebuildIndexes(label, affected);
    }
}
```

### `SchemaDraft.clearPropertyKey`

Bỏ mọi giá trị đã ghi của một thuộc tính OLAP. Khai báo thì vẫn còn.

*Ai gọi: [`SchemaService.clearPropertyKey`](dich-vu.md#schemaserviceclearpropertykey).*

```java 129
public void clearPropertyKey(String name) {
    PropertyKey key = schema().property(name);
    check(
            key.writeType() != WriteType.OLTP,
            "Thuộc tính '%s' là dữ liệu thường, chỉ xóa trắng được thuộc tính OLAP",
            name);
    events.add(new OlapCleared(graph, key));
}
```

- **Dòng 131.** [`DomainException.check`](../shared/chung.md#domainexceptioncheck): Báo yêu cầu sai nếu `ok` là false.

### `SchemaDraft.removePropertyKeys`

- `skipUsed`: thuộc tính đang có loại dùng thì bỏ qua thay vì báo lỗi

*Ai gọi: [`SchemaService.removePropertyKeys`](dich-vu.md#schemaserviceremovepropertykeys).*

```java 139
public void removePropertyKeys(List<String> names, boolean skipUsed) {
    for (String name : names) {
        if (!skipUsed || !isPropertyKeyUsed(name)) {
            removePropertyKey(name);
        }
    }
}
```

- **Dòng 141.** [`SchemaDraft.isPropertyKeyUsed`](#schemadraftispropertykeyused): Có loại nào đang dùng thuộc tính này không, kể cả loại đang được dọn.

### `SchemaDraft.removePropertyKey`

*Ai gọi: [`SchemaDraft.removePropertyKeys`](#schemadraftremovepropertykeys), [`SchemaScript.remove`](kich-ban.md#schemascriptremove). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 147
public void removePropertyKey(String name) {
    check(hasPropertyKey(name), "Chưa khai báo thuộc tính '%s'", name);
    labels.usingProperty(name).ifPresent(user -> {
        check(
                DraftLabels.isAlive(user),
                "Thuộc tính '%s' thuộc loại '%s' đang được dọn, hãy thử lại sau",
                name,
                user.name());
        throw bad("Thuộc tính '%s' đang được loại '%s' dùng", name, user.name());
    });
    PropertyKey removed = properties.remove(name);
    if (removed.writeType() != WriteType.OLTP) {
        events.add(new OlapCleared(graph, removed));
    }
}
```

- **Dòng 149.** [`DraftLabels.usingProperty`](#draftlabelsusingproperty): Một loại đang dùng thuộc tính này, kể cả loại đang được dọn.

### `SchemaDraft.hasPropertyKey`

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey), [`SchemaDraft.removePropertyKey`](#schemadraftremovepropertykey), [`SchemaScript.create`](kich-ban.md#schemascriptcreate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 163
public boolean hasPropertyKey(String name) {
    return properties.containsKey(name);
}
```

### `SchemaDraft.isPropertyKeyUsed`

Có loại nào đang dùng thuộc tính này không, kể cả loại đang được dọn.

*Ai gọi: [`SchemaService.usedPropertyKeys`](dich-vu.md#schemaserviceusedpropertykeys), [`SchemaDraft.removePropertyKeys`](#schemadraftremovepropertykeys).*

```java 168
public boolean isPropertyKeyUsed(String name) {
    return labels.usingProperty(name).isPresent();
}
```

### `SchemaDraft.addVertexLabel`

*Ai gọi: [`SchemaService.addVertexLabel`](dich-vu.md#schemaserviceaddvertexlabel), [`SchemaScript.create`](kich-ban.md#schemascriptcreate).*

```java 174
public void addVertexLabel(VertexForm form) {
    String name = CommonRules.validName("loại đỉnh", form.name());
    checkNameIsFree(labels.vertexLabel(name));
    List<Property> used = propertiesOf(form.properties());
    LabelRules.checkPrimaryKeys(form, used);
    LabelRules.checkTtl(form.ttl(), form.ttlStartTime(), used);
    long id = nextId(counter.vertexLabel(), labels.vertexLabels().stream().mapToLong(VertexLabel::id));
    counter = counter.usedVertexLabel(id);
    labels.put(new VertexLabel(
            id,
            name,
            form.idStrategy(),
            used,
            List.copyOf(form.primaryKeys()),
            List.of(),
            form.openLabelIndex(),
            form.ttl(),
            form.ttlStartTime(),
            LabelStyles.ofVertex(id, form.primaryKeys(), form.style()),
            CommonRules.newUserData(form.userData()),
            Status.CREATED,
            now));
    for (IndexForm index : form.propertyIndexes()) {
        addIndex(labels.vertexLabel(name), index);
    }
}
```

- **Dòng 177.** [`SchemaDraft.propertiesOf`](#schemadraftpropertiesof): Đổi những thuộc tính `forms` nhắc tới thành thuộc tính của một loại, lấy kiểu từ lời khai báo.
- **Dòng 186.** `used,`: Danh sách không sửa được, vì schema được nhiều luồng dùng chung.

### `SchemaDraft.changeVertexLabel`

*Ai gọi: [`SchemaService.changeVertexLabel`](dich-vu.md#schemaservicechangevertexlabel), [`SchemaScript.append`](kich-ban.md#schemascriptappend), [`SchemaScript.eliminate`](kich-ban.md#schemascripteliminate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 201
public void changeVertexLabel(String name, ChangeForm form) {
    changeLabel(schema().vertexLabel(name), form);
}
```

### `SchemaDraft.removeVertexLabels`

- `skipUsed`: loại đỉnh đang có loại cạnh nối vào thì bỏ qua thay vì báo lỗi

*Ai gọi: [`SchemaService.removeVertexLabels`](dich-vu.md#schemaserviceremovevertexlabels).*

```java 206
public void removeVertexLabels(List<String> names, boolean skipUsed) {
    for (String name : names) {
        if (!skipUsed || !isVertexLabelUsed(name)) {
            removeVertexLabel(name);
        }
    }
}
```

- **Dòng 208.** [`SchemaDraft.isVertexLabelUsed`](#schemadraftisvertexlabelused): Có loại cạnh nào đang nối vào loại đỉnh này không.

### `SchemaDraft.removeVertexLabel`

*Ai gọi: [`SchemaDraft.removeVertexLabels`](#schemadraftremovevertexlabels), [`SchemaScript.remove`](kich-ban.md#schemascriptremove). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 214
public void removeVertexLabel(String name) {
    VertexLabel label = schema().vertexLabel(name);
    labels.linkedTo(name).ifPresent(user -> {
        throw bad("Loại đỉnh '%s' đang được loại cạnh '%s' dùng", name, user.name());
    });
    startRemoving(label);
}
```

- **Dòng 216.** [`DraftLabels.linkedTo`](#draftlabelslinkedto): Một loại cạnh đang nối vào loại đỉnh này.
- **Dòng 219.** [`SchemaDraft.startRemoving`](#schemadraftstartremoving): Đánh dấu đang xóa.

### `SchemaDraft.hasVertexLabel`

*Ai gọi: [`SchemaDraft.checkEnds`](#schemadraftcheckends), [`SchemaScript.create`](kich-ban.md#schemascriptcreate).*

```java 222
public boolean hasVertexLabel(String name) {
    return labels.hasVertexLabel(name);
}
```

### `SchemaDraft.isVertexLabelUsed`

Có loại cạnh nào đang nối vào loại đỉnh này không.

*Ai gọi: [`SchemaService.usedVertexLabels`](dich-vu.md#schemaserviceusedvertexlabels), [`SchemaDraft.removeVertexLabels`](#schemadraftremovevertexlabels).*

```java 227
public boolean isVertexLabelUsed(String name) {
    return labels.linkedTo(name).isPresent();
}
```

### `SchemaDraft.addEdgeLabel`

*Ai gọi: [`SchemaService.addEdgeLabel`](dich-vu.md#schemaserviceaddedgelabel), [`SchemaScript.create`](kich-ban.md#schemascriptcreate).*

```java 233
public void addEdgeLabel(EdgeForm form) {
    String name = CommonRules.validName("loại cạnh", form.name());
    checkNameIsFree(labels.edgeLabel(name));
    checkEnds(form);
    String parent = parentOf(form);
    List<Property> used = propertiesOf(form.properties());
    LabelRules.checkSortKeys(form, used);
    LabelRules.checkTtl(form.ttl(), form.ttlStartTime(), used);
    long id = nextId(counter.edgeLabel(), labels.edgeLabels().stream().mapToLong(EdgeLabel::id));
    counter = counter.usedEdgeLabel(id);
    labels.put(new EdgeLabel(
            id,
            name,
            form.edgelabelType(),
            parent,
            form.sourceLabel(),
            form.targetLabel(),
            form.linkMultiTimes(),
            used,
            List.copyOf(form.sortKeys()),
            List.of(),
            form.openLabelIndex(),
            form.ttl(),
            form.ttlStartTime(),
            LabelStyles.ofEdge(id, form.style()),
            CommonRules.newUserData(form.userData()),
            Status.CREATED,
            now));
    for (IndexForm index : form.propertyIndexes()) {
        addIndex(labels.edgeLabel(name), index);
    }
}
```

- **Dòng 237.** [`SchemaDraft.parentOf`](#schemadraftparentof): Tên loại cha, hoặc null nếu đây không phải loại con.

### `SchemaDraft.checkEnds`

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 266
private void checkEnds(EdgeForm form) {
    if (form.edgelabelType() == EdgeLabel.Type.PARENT) {
        LabelRules.checkParentIsBare(form);
        return;
    }
    check(hasVertexLabel(form.sourceLabel()), "Chưa có loại đỉnh nguồn '%s'", form.sourceLabel());
    check(hasVertexLabel(form.targetLabel()), "Chưa có loại đỉnh đích '%s'", form.targetLabel());
}
```

- **Dòng 268.** [`LabelRules.checkParentIsBare`](#labelrulescheckparentisbare): Loại cha chỉ là cái tên chung cho các loại con, nên không mang gì của riêng mình.

### `SchemaDraft.parentOf`

Tên loại cha, hoặc null nếu đây không phải loại con.

*Ai gọi: [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 276
private String parentOf(EdgeForm form) {
    if (form.edgelabelType() != EdgeLabel.Type.SUB) {
        return null;
    }
    String parent = form.parentLabel();
    check(
            hasEdgeLabel(parent) && IndexRules.isParent(labels.edgeLabel(parent)),
            "Chưa có loại cạnh cha '%s'",
            parent);
    return parent;
}
```

### `SchemaDraft.changeEdgeLabel`

*Ai gọi: [`SchemaService.changeEdgeLabel`](dich-vu.md#schemaservicechangeedgelabel), [`SchemaScript.append`](kich-ban.md#schemascriptappend), [`SchemaScript.eliminate`](kich-ban.md#schemascripteliminate).*

```java 288
public void changeEdgeLabel(String name, ChangeForm form) {
    changeLabel(schema().edgeLabel(name), form);
}
```

### `SchemaDraft.removeEdgeLabels`

Xóa cả cha lẫn con trong một lần thì con đi trước, vì loại cha còn con thì không xóa được.

*Ai gọi: [`SchemaService.removeEdgeLabels`](dich-vu.md#schemaserviceremoveedgelabels).*

```java 293
public void removeEdgeLabels(List<String> names) {
    Schema current = schema();
    List<String> parents = new ArrayList<>();
    for (String name : names) {
        if (IndexRules.isParent(current.edgeLabel(name))) {
            parents.add(name);
        } else {
            removeEdgeLabel(name);
        }
    }
    parents.forEach(this::removeEdgeLabel);
}
```

### `SchemaDraft.removeEdgeLabel`

*Ai gọi: [`SchemaDraft.removeEdgeLabels`](#schemadraftremoveedgelabels), [`SchemaScript.remove`](kich-ban.md#schemascriptremove). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 306
public void removeEdgeLabel(String name) {
    EdgeLabel label = schema().edgeLabel(name);
    if (IndexRules.isParent(label)) {
        check(schema().family(label).isEmpty(), "Loại cha '%s' còn loại con", name);
        labels.removeEdgeLabel(name);
    } else {
        startRemoving(label);
    }
}
```

- **Dòng 309.** [`Schema.family`](kieu.md#schemafamily): Các loại con của một loại cha; loại thường thì trả về chính nó.

### `SchemaDraft.hasEdgeLabel`

*Ai gọi: [`SchemaDraft.parentOf`](#schemadraftparentof), [`SchemaScript.create`](kich-ban.md#schemascriptcreate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 316
public boolean hasEdgeLabel(String name) {
    return labels.hasEdgeLabel(name);
}
```

### `SchemaDraft.changeLabel`

*Ai gọi: [`SchemaDraft.changeVertexLabel`](#schemadraftchangevertexlabel), [`SchemaDraft.changeEdgeLabel`](#schemadraftchangeedgelabel).*

```java 322
private void changeLabel(Label label, ChangeForm form) {
    List<Property> used = withAppendedProperties(label, withNullableProperties(label, form), form);
    long ttl = form.ttl() == null ? label.ttl() : form.ttl();
    String ttlStartTime = null;
    if (ttl != 0) {
        ttlStartTime = form.ttlStartTime() == null ? label.ttlStartTime() : form.ttlStartTime();
    }
    LabelRules.checkTtl(ttl, ttlStartTime, used);
    Map<String, Object> style = LabelStyles.merge(label.style(), form.style());
    Map<String, Object> userData =
            CommonRules.mergeUserData(label.userData(), form.userData(), form.removeUserData());
    labels.put(
            label.with(used, label.propertyIndexes(), style, label.status()).with(ttl, ttlStartTime, userData));
    for (String index : form.removePropertyIndexes()) {
        removeIndex(labels.current(label), index);
    }
    for (IndexForm index : form.appendPropertyIndexes()) {
        addIndex(labels.current(label), index);
    }
}
```

- **Dòng 323.** [`SchemaDraft.withNullableProperties`](#schemadraftwithnullableproperties): Thuộc tính của loại, trong đó những thuộc tính `form` nêu ra từ nay được để trống.
- **Dòng 324.** [`Label.ttl`](kieu.md#labeljava): Thời hạn sống tính bằng mili giây, 0 là không hết hạn.
- **Dòng 327.** [`Label.ttlStartTime`](kieu.md#labeljava): Thuộc tính ngày giờ dùng làm mốc tính thời hạn.
- **Dòng 330.** [`LabelStyles.merge`](#labelstylesmerge): Mục nào trong `wanted` là null thì giữ nguyên như `base`.
- **Dòng 332.** [`Label.userData`](kieu.md#labeljava): Thông tin tự đặt, máy chủ chỉ giữ hộ.
- **Dòng 334.** [`Label.with`](kieu.md#labeljava): Bản sao với những phần sửa được đã thay.
- **Dòng 336.** [`SchemaDraft.removeIndex`](#schemadraftremoveindex-2): Đánh dấu đang xóa. [`DraftLabels.current`](#draftlabelscurrent): Bản mới nhất của loại này.

### `SchemaDraft.withNullableProperties`

Thuộc tính của loại, trong đó những thuộc tính `form` nêu ra từ nay được để trống.

*Ai gọi: [`SchemaDraft.changeLabel`](#schemadraftchangelabel).*

```java 344
private static List<Property> withNullableProperties(Label label, ChangeForm form) {
    List<Property> changed = new ArrayList<>(label.properties());
    for (String name : form.nullableProperties()) {
        Property property = label.property(name)
                .orElseThrow(() -> bad("Loại '%s' không có thuộc tính '%s'", label.name(), name));
        check(!label.keys().contains(name), "Thuộc tính '%s' tạo nên ID nên phải luôn có", name);
        Property nullable = new Property(name, true, property.dataType(), property.cardinality());
        changed.set(changed.indexOf(property), nullable);
    }
    return changed;
}
```

- **Dòng 349.** [`Label.keys`](kieu.md#labeljava): Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh.

### `SchemaDraft.withAppendedProperties`

*Ai gọi: [`SchemaDraft.changeLabel`](#schemadraftchangelabel).*

```java 356
private List<Property> withAppendedProperties(Label label, List<Property> existing, ChangeForm form) {
    List<Property> appended = propertiesOf(form.appendProperties());
    check(appended.isEmpty() || !IndexRules.isParent(label), "Loại cha không có thuộc tính");
    for (Property added : appended) {
        String name = added.name();
        check(label.property(name).isEmpty(), "Loại '%s' đã có thuộc tính '%s'", label.name(), name);
        check(added.nullable(), "Thuộc tính '%s' thêm sau nên phải cho phép trống, vì dữ liệu cũ chưa có nó", name);
    }
    return Stream.concat(existing.stream(), appended.stream()).toList();
}
```

- **Dòng 361.** `isEmpty` của `Optional`: có phải là không có giá trị không.

### `SchemaDraft.startRemoving`

Đánh dấu đang xóa. Đỉnh, cạnh của loại này được dọn ở nền, xong mới tới lượt `dropLabel`.

*Ai gọi: [`SchemaDraft.removeVertexLabel`](#schemadraftremovevertexlabel), [`SchemaDraft.removeEdgeLabel`](#schemadraftremoveedgelabel).*

```java 368
private void startRemoving(Label label) {
    labels.put(label.with(label.properties(), label.propertyIndexes(), label.style(), Status.DELETING));
    events.add(new LabelRemoved(graph, label));
}
```

### `SchemaDraft.dropLabel`

Bỏ hẳn một loại đã dọn xong.

*Ai gọi: [`SchemaService.labelCleaned`](dich-vu.md#schemaservicelabelcleaned). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 374
public void dropLabel(Label label) {
    labels.dropDeleted(label);
}
```

- **Dòng 375.** [`DraftLabels.dropDeleted`](#draftlabelsdropdeleted): Chỉ bỏ loại đang được dọn: tên cũ có thể đã được dùng lại cho một loại mới.

### `SchemaDraft.propertiesOf`

Đổi những thuộc tính `forms` nhắc tới thành thuộc tính của một loại, lấy kiểu từ lời khai báo.

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.withAppendedProperties`](#schemadraftwithappendedproperties).*

```java 379
private List<Property> propertiesOf(List<UseForm> forms) {
    Map<String, Property> used = new LinkedHashMap<>();
    for (UseForm form : forms) {
        String name = form.name();
        PropertyKey key = properties.get(name);
        check(key != null, "Chưa khai báo thuộc tính '%s'", name);
        check(
                key.writeType() == WriteType.OLTP,
                "Thuộc tính OLAP '%s' gắn được vào mọi đỉnh, không khai báo trong một loại",
                name);
        check(!used.containsKey(name), "Thuộc tính '%s' bị lặp", name);
        used.put(name, new Property(name, form.nullable(), key.dataType(), key.cardinality()));
    }
    return List.copyOf(used.values());
}
```

- **Dòng 382.** `String name = form.name();`: Thuộc tính phải được khai báo trước, sau đó loại đỉnh mới dùng nó.

### `SchemaDraft.addIndex`

Đúng một trong hai tên loại có giá trị, tên kia là null.

*Ai gọi: [`SchemaScript.create`](kich-ban.md#schemascriptcreate).*

```java 398
public void addIndex(String vertexLabel, String edgeLabel, IndexForm form) {
    Label label = vertexLabel != null ? schema().vertexLabel(vertexLabel) : schema().edgeLabel(edgeLabel);
    addIndex(label, form);
}
```

### `SchemaDraft.addIndex (2)`

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.changeLabel`](#schemadraftchangelabel), [`SchemaDraft.addIndex`](#schemadraftaddindex).*

```java 403
private void addIndex(Label label, IndexForm form) {
    String name = CommonRules.validName("chỉ mục", form.name());
    checkIndexNameIsFree(name);
    IndexRules.checkForm(label, form);
    removeIndexesCoveredBy(label, form);
    long id = nextId(counter.indexLabel(), labels.indexes().mapToLong(Index::id));
    counter = counter.usedIndexLabel(id);
    Index added = new Index(
            id,
            name,
            form.type(),
            List.copyOf(form.fields()),
            firstStatus(label, form),
            CommonRules.newUserData(form.userData()),
            now);
    List<Index> all = Stream.concat(labels.current(label).propertyIndexes().stream(), Stream.of(added))
            .toList();
    labels.put(labels.current(label).with(all));
    if (added.status() == Status.CREATING) {
        events.add(new IndexAdded(graph, labels.current(label), added, false));
    }
}
```

- **Dòng 407.** [`SchemaDraft.removeIndexesCoveredBy`](#schemadraftremoveindexescoveredby): Chỉ mục sắp thêm mà thừa thì báo lỗi; còn nếu nó làm thay được chỉ mục cũ thì bỏ chỉ mục cũ.
- **Dòng 418.** `of` của `Stream`: tạo dòng phần tử từ các giá trị ghi sẵn.

### `SchemaDraft.checkIndexNameIsFree`

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 426
private void checkIndexNameIsFree(String name) {
    labels.indexes().filter(index -> index.name().equals(name)).findFirst().ifPresent(existing -> {
        if (DraftLabels.isAlive(existing)) {
            throw conflict("Đã có chỉ mục '%s'", name);
        }
        throw conflict("Chỉ mục cũ tên '%s' đang được dọn, hãy thử lại sau", name);
    });
}
```

### `SchemaDraft.removeIndexesCoveredBy`

Chỉ mục sắp thêm mà thừa thì báo lỗi; còn nếu nó làm thay được chỉ mục cũ thì bỏ chỉ mục cũ.

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 436
private void removeIndexesCoveredBy(Label label, IndexForm form) {
    for (Index old : label.propertyIndexes()) {
        if (!DraftLabels.isAlive(old)) {
            continue;
        }
        check(
                !IndexRules.covers(old.type(), old.fields(), form.type(), form.fields()),
                "Không cần chỉ mục '%s', vì chỉ mục '%s' đã làm được việc của nó",
                form.name(),
                old.name());
        if (IndexRules.covers(form.type(), form.fields(), old.type(), old.fields())) {
            removeIndex(labels.current(label), old.name());
        }
    }
}
```

- **Dòng 439.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 442.** [`IndexRules.covers`](#indexrulescovers): Chỉ mục `wide` trả lời được mọi câu hỏi mà chỉ mục `narrow` trả lời.

### `SchemaDraft.firstStatus`

*Ai gọi: [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 452
private Status firstStatus(Label label, IndexForm form) {
    boolean labelIsNew = label instanceof VertexLabel
            ? before.vertexLabel(label.id()) == null
            : before.edgeLabel(label.id()) == null;
    if (labelIsNew) {
        // Loại vừa tạo trong lần đổi này chưa có dữ liệu nào nên chỉ mục dùng được ngay.
        return Status.CREATED;
    }
    return form.rebuild() ? Status.CREATING : Status.INVALID;
}
```

- **Dòng 454.** [`Label.id`](kieu.md#labeljava): Số hiệu ghi xuống RocksDB.
- **Dòng 460.** `form.rebuild() ? Status.CREATING : Status.INVALID`: Người dùng chọn "để sau" thì chỉ mục ở trạng thái chưa dùng được. Nếu ghi là đã xong, câu tìm sẽ bỏ sót dữ liệu cũ.

### `SchemaDraft.rebuildIndex`

*Ai gọi: [`SchemaService.rebuildIndex`](dich-vu.md#schemaservicerebuildindex). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 463
public void rebuildIndex(String name) {
    Label label = labels.owningIndex(name);
    rebuildIndexes(
            label,
            label.propertyIndexes().stream()
                    .filter(index -> index.name().equals(name))
                    .toList());
}
```

- **Dòng 464.** [`DraftLabels.owningIndex`](#draftlabelsowningindex): Loại có chỉ mục mang tên này.

### `SchemaDraft.rebuildIndexes`

*Ai gọi: [`SchemaDraft.rebuildIndexesUsing`](#schemadraftrebuildindexesusing), [`SchemaDraft.rebuildIndex`](#schemadraftrebuildindex).*

```java 472
private void rebuildIndexes(Label label, List<Index> indexes) {
    for (Index index : indexes) {
        check(index.status() != Status.CREATING, "Chỉ mục '%s' đang được dựng rồi", index.name());
        labels.setIndexStatus(index.id(), Status.CREATING);
        events.add(new IndexAdded(graph, label, index, true));
    }
}
```

### `SchemaDraft.finishIndexBuild`

Ghi nhận việc dựng chỉ mục đã xong hoặc đã hỏng. Chỉ mục bị xóa trong lúc dựng thì bỏ qua.

*Ai gọi: [`SchemaService.indexBuilt`](dich-vu.md#schemaserviceindexbuilt). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 481
public void finishIndexBuild(long id, boolean success) {
    boolean stillBuilding =
            labels.indexes().anyMatch(index -> index.id() == id && index.status() == Status.CREATING);
    if (stillBuilding) {
        labels.setIndexStatus(id, success ? Status.CREATED : Status.INVALID);
    }
}
```

### `SchemaDraft.removeIndex`

*Ai gọi: [`SchemaScript.remove`](kich-ban.md#schemascriptremove).*

```java 489
public void removeIndex(String name) {
    removeIndex(labels.owningIndex(name), name);
}
```

### `SchemaDraft.removeIndex (2)`

Đánh dấu đang xóa. Các dòng của chỉ mục được dọn ở nền, xong mới tới lượt `dropIndex`.

*Ai gọi: [`SchemaDraft.changeLabel`](#schemadraftchangelabel), [`SchemaDraft.removeIndexesCoveredBy`](#schemadraftremoveindexescoveredby), [`SchemaDraft.removeIndex`](#schemadraftremoveindex).*

```java 494
private void removeIndex(Label label, String name) {
    Index index = label.propertyIndexes().stream()
            .filter(candidate -> candidate.name().equals(name) && DraftLabels.isAlive(candidate))
            .findFirst()
            .orElseThrow(() -> bad("Loại '%s' không có chỉ mục '%s'", label.name(), name));
    labels.setIndexStatus(index.id(), Status.DELETING);
    events.add(new IndexRemoved(graph, label, index));
}
```

### `SchemaDraft.dropIndex`

Bỏ hẳn một chỉ mục đã dọn xong.

*Ai gọi: [`SchemaService.indexCleaned`](dich-vu.md#schemaserviceindexcleaned). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 504
public void dropIndex(long id) {
    labels.dropIndex(id);
}
```

### `SchemaDraft.hasIndex`

*Ai gọi: [`SchemaScript.create`](kich-ban.md#schemascriptcreate).*

```java 508
public boolean hasIndex(String name) {
    return labels.indexes().anyMatch(index -> index.name().equals(name) && DraftLabels.isAlive(index));
}
```

### `SchemaDraft.nextId`

*Ai gọi: [`SchemaDraft.addPropertyKey`](#schemadraftaddpropertykey), [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel), [`SchemaDraft.addIndex`](#schemadraftaddindex-2).*

```java 514
private static long nextId(long last, LongStream used) {
    long id = last + 1;
    if (used.anyMatch(other -> other == id)) {
        throw conflict("Số hiệu %d đã có chủ", id);
    }
    return id;
}
```

- **Dòng 517.** `throw conflict("Số hiệu %d đã có chủ", id)`: Không bao giờ xảy ra khi mọi thứ đúng. Đây là chốt an toàn: thà dừng lại còn hơn để hai loại chung một số.

### `SchemaDraft.checkNameIsFree`

*Ai gọi: [`SchemaDraft.addVertexLabel`](#schemadraftaddvertexlabel), [`SchemaDraft.addEdgeLabel`](#schemadraftaddedgelabel).*

```java 522
private static void checkNameIsFree(Label existing) {
    if (existing == null) {
        return;
    }
    if (DraftLabels.isAlive(existing)) {
        throw conflict("Đã có loại '%s'", existing.name());
    }
    throw conflict("Loại cũ tên '%s' đang được dọn, hãy thử lại sau", existing.name());
}
```

## `SchemaForms.java`

*Lớp, 132 dòng, `schema/domain/SchemaForms.java`.*

Những gì người dùng gửi lên để khai báo. Câu lệnh schema cũng được đổi thành các mẫu này rồi mới kiểm tra.

Các "tờ đơn" người dùng nộp. JSON từ giao diện được Jackson đổi thẳng thành các record này. Kịch bản schema cũng được đổi thành chúng, nên hai đường vào cùng đi qua một bộ luật.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

**Dùng của dự án:** [`EdgeLabel`](kieu.md#edgelabeljava), [`Index`](kieu.md#indexjava), [`PropertyKey`](kieu.md#propertykeyjava), [`VertexLabel`](kieu.md#vertexlabeljava).

### Khai báo

```java 11
public final class SchemaForms {
    private SchemaForms() {}
```

### `SchemaForms.PropertyForm`

Khai báo một thuộc tính. Bỏ trống phần nào thì dùng mặc định của phần đó.

```java 15
public record PropertyForm(
        String name,
        PropertyKey.DataType dataType,
        PropertyKey.Cardinality cardinality,
        PropertyKey.AggregateType aggregateType,
        PropertyKey.WriteType writeType,
        Map<String, Object> userData) {
```

### `SchemaForms.PropertyForm (tạo)`

*Ai gọi: [`ScriptForms.propertyKey`](kich-ban.md#scriptformspropertykey). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 22
public PropertyForm {
    dataType = dataType == null ? PropertyKey.DataType.TEXT : dataType;
    cardinality = cardinality == null ? PropertyKey.Cardinality.SINGLE : cardinality;
    writeType = writeType == null ? PropertyKey.WriteType.OLTP : writeType;
}
```

- **Dòng 23.** `dataType = dataType == null`: Không nói kiểu thì hiểu là chữ. Điền giá trị mặc định ngay ở hàm tạo của record nên không chỗ nào phải nhớ điền.

### `SchemaForms.UseForm`

Dùng một thuộc tính đã khai báo trong một loại.

```java 30
public record UseForm(String name, boolean nullable) {}
```

### `SchemaForms.IndexForm`

- `rebuild`: có đưa ngay dữ liệu đang có vào chỉ mục không. Nếu không thì chỉ mục chưa dùng được, đợi tới khi có người bấm dựng lại

```java 36
public record IndexForm(
        String name, Index.Type type, List<String> fields, Map<String, Object> userData, Boolean rebuild) {
```

### `SchemaForms.IndexForm (tạo)`

*Ai gọi: [`ScriptForms.indexLabel`](kich-ban.md#scriptformsindexlabel). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 38
public IndexForm {
    fields = orEmpty(fields);
    rebuild = rebuild == null || rebuild;
}
```

- **Dòng 40.** `rebuild = rebuild == null || rebuild;`: `Boolean` viết hoa có ba trạng thái: đúng, sai, không nói. Dòng này đổi "không nói" thành "đúng".

### `SchemaForms.VertexForm`

Khai báo một loại đỉnh.

```java 45
public record VertexForm(
        String name,
        VertexLabel.IdStrategy idStrategy,
        List<UseForm> properties,
        List<String> primaryKeys,
        List<IndexForm> propertyIndexes,
        Boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData) {
```

### `SchemaForms.VertexForm (tạo)`

*Ai gọi: [`ScriptForms.vertexLabel`](kich-ban.md#scriptformsvertexlabel).*

```java 56
public VertexForm {
    properties = orEmpty(properties);
    primaryKeys = orEmpty(primaryKeys);
    propertyIndexes = orEmpty(propertyIndexes);
    openLabelIndex = openLabelIndex == null || openLabelIndex;
}
```

### `SchemaForms.EdgeForm`

Khai báo một loại cạnh.

```java 65
public record EdgeForm(
        String name,
        EdgeLabel.Type edgelabelType,
        String parentLabel,
        String sourceLabel,
        String targetLabel,
        boolean linkMultiTimes,
        List<UseForm> properties,
        List<String> sortKeys,
        List<IndexForm> propertyIndexes,
        Boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData) {
```

### `SchemaForms.EdgeForm (tạo)`

*Ai gọi: [`ScriptForms.edgeLabel`](kich-ban.md#scriptformsedgelabel).*

```java 80
public EdgeForm {
    edgelabelType = edgelabelType == null ? EdgeLabel.Type.NORMAL : edgelabelType;
    properties = orEmpty(properties);
    sortKeys = orEmpty(sortKeys);
    propertyIndexes = orEmpty(propertyIndexes);
    openLabelIndex = openLabelIndex == null || openLabelIndex;
}
```

### `SchemaForms.ChangeForm`

Phần nào null là giữ nguyên.

- `nullableProperties`: những thuộc tính đang bắt buộc, từ nay được để trống
- `ttl`: thời hạn mới, chỉ áp dụng cho những gì ghi từ lúc này
- `ttlStartTime`: mốc mới để tính thời hạn
- `userData`: thêm vào hoặc thay từng mục trong thông tin tự đặt
- `removeUserData`: tên những mục bỏ đi

```java 98
public record ChangeForm(
        Map<String, Object> style,
        List<UseForm> appendProperties,
        List<IndexForm> appendPropertyIndexes,
        List<String> removePropertyIndexes,
        List<String> nullableProperties,
        Long ttl,
        String ttlStartTime,
        Map<String, Object> userData,
        List<String> removeUserData) {
```

- **Dòng 104.** `Long ttl`: `Long` viết hoa vì cần phân biệt "không nhắc tới, giữ nguyên" (null) với "bỏ thời hạn" (0).

### `SchemaForms.ChangeForm (tạo)`

*Ai gọi: [`SchemaScript.appendToLabel`](kich-ban.md#schemascriptappendtolabel), [`SchemaScript.eliminate`](kich-ban.md#schemascripteliminate). Kiểm thử gọi thẳng: `AnswerTest`, `ExtractTest`, `SchemaDraftTest`.*

```java 108
public ChangeForm {
    appendProperties = orEmpty(appendProperties);
    appendPropertyIndexes = orEmpty(appendPropertyIndexes);
    removePropertyIndexes = orEmpty(removePropertyIndexes);
    nullableProperties = orEmpty(nullableProperties);
    removeUserData = orEmpty(removeUserData);
}
```

### `SchemaForms.ChangePropertyForm`

Sửa thông tin tự đặt của một thuộc tính, trong đó có giá trị mặc định ở mục `~default_value`.

- `userData`: thêm vào hoặc thay từng mục
- `removeUserData`: tên những mục bỏ đi

```java 123
public record ChangePropertyForm(Map<String, Object> userData, List<String> removeUserData) {
```

### `SchemaForms.ChangePropertyForm (tạo)`

*Ai gọi: [`SchemaScript.appendToProperty`](kich-ban.md#schemascriptappendtoproperty), [`SchemaScript.eliminate`](kich-ban.md#schemascripteliminate). Kiểm thử gọi thẳng: `MergeTest`, `SchemaDraftTest`.*

```java 124
public ChangePropertyForm {
    removeUserData = orEmpty(removeUserData);
}
```

### `SchemaForms.orEmpty`

*Ai gọi: [`SchemaForms.IndexForm`](#schemaformsindexform-tạo), [`SchemaForms.VertexForm`](#schemaformsvertexform-tạo), [`SchemaForms.EdgeForm`](#schemaformsedgeform-tạo), [`SchemaForms.ChangeForm`](#schemaformschangeform-tạo), [`SchemaForms.ChangePropertyForm`](#schemaformschangepropertyform-tạo).*

```java 129
private static <T> List<T> orEmpty(List<T> list) {
    return list == null ? List.of() : list;
}
```

## `SchemaTemplate.java`

*Dòng của bảng SQL, 18 dòng, `schema/domain/SchemaTemplate.java`.*

Câu lệnh schema được lưu lại để dùng cho nhiều đồ thị trong cùng không gian.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).

### Khai báo

```java 10
@Table
public record SchemaTemplate(
        @Id @JsonIgnore Long id,
        String space,
        String name,
        @JsonProperty("schema") String script,
        String creator,
        @JsonProperty("create_time") LocalDateTime createdAt,
        @JsonProperty("update_time") LocalDateTime updatedAt) {}
```

- **Dòng 10.** [`@Table`](../annotation.md#table) Mỗi đối tượng là một dòng của bảng `schema_template`.
- **Dòng 12.** [`@Id`](../annotation.md#id) `id` là khóa chính. Để null khi thêm mới, SQL sẽ cấp số. [`@JsonIgnore`](../annotation.md#jsonignore) Trường này không được gửi ra ngoài.
- **Dòng 15.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `schema`.
- **Dòng 17.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `create_time`.
- **Dòng 18.** [`@JsonProperty`](../annotation.md#jsonproperty) Trong JSON, trường này tên là `update_time`.

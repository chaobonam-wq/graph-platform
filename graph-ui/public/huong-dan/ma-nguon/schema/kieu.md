# Loại đỉnh, loại cạnh, thuộc tính, chỉ mục

Thuộc module [`schema`](../schema.md).

Trang này có 10 file:

| File | Loại | Việc của nó |
|---|---|---|
| [`schema/model/package-info.java`](#schemamodelpackage-infojava) | Khai báo package | Schema của một đồ thị. |
| [`EdgeLabel.java`](#edgelabeljava) | Record | Khai báo một loại cạnh, ví dụ `quen` đi từ `người` tới `người`. |
| [`Index.java`](#indexjava) | Record | Chỉ mục của một loại đỉnh hoặc loại cạnh. |
| [`Label.java`](#labeljava) | Sealed interface | Loại đỉnh hoặc loại cạnh. |
| [`Property.java`](#propertyjava) | Record | Một thuộc tính được dùng trong một loại đỉnh hoặc loại cạnh. |
| [`PropertyKey.java`](#propertykeyjava) | Record | Khai báo một thuộc tính. |
| [`Schema.java`](#schemajava) | Lớp | Toàn bộ khai báo của một đồ thị tại một phiên bản. |
| [`Status.java`](#statusjava) | Enum | Trạng thái của một loại hoặc một chỉ mục. |
| [`Values.java`](#valuesjava) | Lớp | Đổi giá trị thuộc tính giữa JSON và Java. |
| [`VertexLabel.java`](#vertexlabeljava) | Record | Một loại đỉnh, ví dụ "người" hoặc "công ty": đỉnh loại này có những thuộc tính nào và ID được lấy từ đâu. |

## `schema/model/package-info.java`

Schema của một đồ thị. Các miền khác dùng được.

```java 2
@NamedInterface("model")
package vn.graphplatform.schema.model;
```

- **Dòng 2.** [`@NamedInterface`](../annotation.md#namedinterface) Mở ra ngoài với tên `model`. Module khác khai `tên-module::model` thì mới được dùng.

## `EdgeLabel.java`

*Record, 93 dòng, `schema/model/EdgeLabel.java`.*

Khai báo một loại cạnh, ví dụ `quen` đi từ `người` tới `người`.

- `parentLabel`: tên loại cha, chỉ có ở loại con
- `linkMultiTimes`: hai đỉnh nối với nhau được nhiều lần, phân biệt bằng khóa sắp xếp

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 11
public record EdgeLabel(
        long id,
        String name,
        Type edgelabelType,
        String parentLabel,
        String sourceLabel,
        String targetLabel,
        boolean linkMultiTimes,
        List<Property> properties,
        List<String> sortKeys,
        List<Index> propertyIndexes,
        boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData,
        Status status,
        LocalDateTime createTime)
        implements Label {
```

- **Dòng 11.** `implements`: [`Label`](#labeljava) (Loại đỉnh hoặc loại cạnh).
- **Dòng 18.** `boolean linkMultiTimes`: An chuyển tiền cho Bình **nhiều lần**. Nếu chỉ cho nối một lần thì lần chuyển thứ hai đè lên lần đầu. Bật cờ này và chọn `luc` làm khóa sắp xếp, mỗi lần chuyển thành một cạnh riêng.

### `EdgeLabel (tạo)`

*Ai gọi: [`SchemaDraft.addEdgeLabel`](luat.md#schemadraftaddedgelabel), [`EdgeLabel.with`](#edgelabelwith), [`EdgeLabel.with`](#edgelabelwith-2).*

```java 30
public EdgeLabel {
    properties = Values.fixed(properties);
    sortKeys = Values.fixed(sortKeys);
    propertyIndexes = Values.fixed(propertyIndexes);
    style = Values.fixed(style);
    userData = Values.fixed(userData);
}
```

- **Dòng 34.** [`Values.fixed`](#valuesfixed): Bản chép không sửa được, giữ đúng thứ tự.

### `EdgeLabel.Type`

Loại cạnh đứng một mình, làm nhóm cho các loại khác, hay thuộc về một nhóm.

`PARENT` là loại cha chỉ để gom, ví dụ "liên hệ" gom "gọi điện" và "nhắn tin". Hỏi theo loại cha là ra cả hai.

```java 39
public enum Type {
    NORMAL,
    PARENT,
    SUB
}
```

- **Dòng 39.** `enum`: một danh sách giá trị cố định, không ai tạo thêm được.

### `EdgeLabel.keys`

*Làm theo lời hứa của [`Label.keys`](#labeljava). Ai gọi: [`LabelFieldsResponse.of`](../graphdata/dich-vu.md#labelfieldsresponseof), [`PropertyValidator.change`](../graphdata/ghi.md#propertyvalidatorchange), [`AccessPathEstimator.coveredKeys`](../query/ke-hoach.md#accesspathestimatorcoveredkeys), [`SchemaDraft.withNullableProperties`](luat.md#schemadraftwithnullableproperties), [`Schema.without`](#schemawithout).*

```java 45
@Override
public List<String> keys() {
    return sortKeys;
}
```

- **Dòng 45.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `EdgeLabel.with`

*Làm theo lời hứa của [`Label.with`](#labeljava). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaDraft.startRemoving`](luat.md#schemadraftstartremoving), [`Label.with`](#labelwith-3), [`Schema.without`](#schemawithout).*

```java 50
@Override
public EdgeLabel with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status) {
    return new EdgeLabel(
            id,
            name,
            edgelabelType,
            parentLabel,
            sourceLabel,
            targetLabel,
            linkMultiTimes,
            properties,
            sortKeys,
            indexes,
            openLabelIndex,
            ttl,
            ttlStartTime,
            style,
            userData,
            status,
            createTime);
}
```

### `EdgeLabel.with (2)`

*Làm theo lời hứa của [`Label.with`](#labeljava). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel).*

```java 72
@Override
public EdgeLabel with(long ttl, String ttlStartTime, Map<String, Object> userData) {
    return new EdgeLabel(
            id,
            name,
            edgelabelType,
            parentLabel,
            sourceLabel,
            targetLabel,
            linkMultiTimes,
            properties,
            sortKeys,
            propertyIndexes,
            openLabelIndex,
            ttl,
            ttlStartTime,
            style,
            userData,
            status,
            createTime);
}
```

## `Index.java`

*Record, 42 dòng, `schema/model/Index.java`.*

Chỉ mục của một loại đỉnh hoặc loại cạnh. `id` là số hiệu ghi xuống RocksDB, `userData` là thông tin tự đặt.

- `createTime`: null nếu chỉ mục có từ trước khi lúc tạo được ghi lại

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 13
public record Index(
        long id,
        String name,
        Type type,
        List<String> fields,
        Status status,
        Map<String, Object> userData,
        LocalDateTime createTime) {
```

- **Dòng 13.** `record`: gói dữ liệu không sửa được. Java tự viết hàm tạo, hàm đọc từng trường, `equals`, `hashCode`, `toString`.

### `Index (tạo)`

*Ai gọi: [`OlapProperties.index`](../graphdata/chi-muc.md#olappropertiesindex), [`SchemaDraft.addIndex`](luat.md#schemadraftaddindex-2), [`Index.with`](#indexwith), [`Index.with`](#indexwith-2).*

```java 21
public Index {
    fields = Values.fixed(fields);
    userData = Values.fixed(userData);
}
```

- **Dòng 23.** [`Values.fixed`](#valuesfixed): Bản chép không sửa được, giữ đúng thứ tự.

### `Index.Type`

Chỉ mục tìm được theo kiểu nào.

Năm kiểu, mỗi kiểu trả lời một dạng câu hỏi:

| Kiểu | Trả lời | Ví dụ |
|---|---|---|
| `SECONDARY` | Bằng đúng giá trị | thành phố = "Huế" |
| `RANGE` | Trong khoảng | số dư từ 1 tỷ tới 5 tỷ |
| `SEARCH` | Có chứa từ này | địa chỉ có chữ "Lê Lợi" |
| `SHARD` | Bằng ở thuộc tính đầu, trong khoảng ở thuộc tính cuối | thành phố = "Huế" và tuổi trên 60 |
| `UNIQUE` | Không trả lời câu nào, chỉ cấm trùng | số căn cước |

```java 27
public enum Type {
    SECONDARY,
    RANGE,
    SEARCH,
    SHARD,
    UNIQUE
}
```

### `Index.with`

*Ai gọi: [`DraftLabels.setIndexStatus`](luat.md#draftlabelssetindexstatus).*

```java 35
public Index with(Status status) {
    return new Index(id, name, type, fields, status, userData, createTime);
}
```

### `Index.with (2)`

*Không thấy chỗ nào trong mã gọi thẳng hàm này.*

```java 39
public Index with(Map<String, Object> userData) {
    return new Index(id, name, type, fields, status, userData, createTime);
}
```

## `Label.java`

*Sealed interface, 59 dòng, `schema/model/Label.java`.*

Loại đỉnh hoặc loại cạnh.

Loại đỉnh và loại cạnh giống nhau tới tám phần, nên phần chung nằm ở interface này. Chỗ nào chỉ cần tên, thuộc tính, chỉ mục thì nhận `Label`, viết một lần dùng cho cả hai.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Optional` (có thể có, có thể không, thay cho trả về null).

### Khai báo

```java 9
public sealed interface Label permits VertexLabel, EdgeLabel {
    /** Số hiệu ghi xuống RocksDB. Loại đỉnh và loại cạnh đánh số riêng nên có thể trùng nhau. */
    long id();

    String name();

    List<Property> properties();

    List<Index> propertyIndexes();

    /** Thời hạn sống tính bằng mili giây, 0 là không hết hạn. */
    long ttl();

    /** Thuộc tính ngày giờ dùng làm mốc tính thời hạn. Null thì tính từ lúc ghi. */
    String ttlStartTime();

    Map<String, Object> style();

    /** Thông tin tự đặt, máy chủ chỉ giữ hộ. */
    Map<String, Object> userData();

    Status status();

    LocalDateTime createTime();

    /** Thuộc tính tạo nên ID nên không sửa được: khóa chính của đỉnh, khóa sắp xếp của cạnh. */
    List<String> keys();

    /** Bản sao với những phần sửa được đã thay. */
    Label with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status);

    Label with(long ttl, String ttlStartTime, Map<String, Object> userData);
```

- **Dòng 9.** `public sealed interface Label permits VertexLabel, EdgeLabel`: `sealed` nghĩa là chỉ hai lớp được kể tên mới được thực hiện. Nhờ biết chắc chỉ có hai, câu `switch (label)` không cần nhánh "còn lại". `permits`: chỉ `VertexLabel`, `EdgeLabel` được thực hiện interface này, nên `switch` theo kiểu không sót trường hợp nào.
- **Dòng 11.** `id`. Ai gọi: [`IndexPlanner.plan`](../graphdata/chi-muc.md#indexplannerplan), [`SchemaJob.Target.of`](../graphdata/bao-tri.md#schemajobtargetof), [`ElementMatcher.matches`](../graphdata/doc.md#elementmatchermatches-2), [`ElementVisibility.readable`](../graphdata/doc.md#elementvisibilityreadable), [`LabelReader.slice`](../graphdata/doc.md#labelreaderslice), [`LabelReader.countParts`](../graphdata/doc.md#labelreadercountparts) và 14 chỗ khác.
- **Dòng 13.** `name`. Ai gọi: [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`OneStepQuestion.along`](../ai/viet-cau.md#onestepquestionalong), [`OneStepQuestion.about`](../ai/viet-cau.md#onestepquestionabout), [`QuotedNames.fix`](../ai/viet-cau.md#quotednamesfix), [`SchemaExamples.spoken`](../ai/viet-cau.md#schemaexamplesspoken), [`SchemaExamples.value`](../ai/viet-cau.md#schemaexamplesvalue) và 42 chỗ khác.
- **Dòng 15.** `properties`. Ai gọi: [`ValueSamples.values`](../ai/viet-cau.md#valuesamplesvalues), [`OneStepQuestion.answer`](../ai/viet-cau.md#onestepquestionanswer), [`SchemaExamples.date`](../ai/viet-cau.md#schemaexamplesdate), [`SchemaText.properties`](../ai/viet-cau.md#schematextproperties), [`SchemaSuggester.names`](../ai/rut-trich.md#schemasuggesternames), [`ProposalMerger.values`](../ai/rut-trich.md#proposalmergervalues) và 15 chỗ khác.
- **Dòng 17.** `propertyIndexes`. Ai gọi: [`SchemaText.indexed`](../ai/viet-cau.md#schematextindexed), [`IndexPlanner.plan`](../graphdata/chi-muc.md#indexplannerplan), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`ElementRows.of`](../graphdata/ma-hoa.md#elementrowsof), [`PropertyValidator.combine`](../graphdata/ghi.md#propertyvalidatorcombine), [`Splitter.addUnique`](../ingest/nap.md#splitteraddunique) và 17 chỗ khác.
- **Dòng 20.** `ttl`. Ai gọi: [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`LabelReader.countParts`](../graphdata/doc.md#labelreadercountparts), [`ExpirationPolicy.expiry`](../graphdata/ghi.md#expirationpolicyexpiry), [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaScriptWriter.commonOptions`](kich-ban.md#schemascriptwritercommonoptions).
- **Dòng 23.** `ttlStartTime`. Ai gọi: [`ExpirationPolicy.expiry`](../graphdata/ghi.md#expirationpolicyexpiry), [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaScriptWriter.commonOptions`](kich-ban.md#schemascriptwritercommonoptions).
- **Dòng 25.** `style`. Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaDraft.startRemoving`](luat.md#schemadraftstartremoving), [`Label.with`](#labelwith-3), [`Schema.without`](#schemawithout), [`SchemaScriptController.picture`](dich-vu.md#schemascriptcontrollerpicture-3).
- **Dòng 28.** `userData`. Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaScriptWriter.commonOptions`](kich-ban.md#schemascriptwritercommonoptions).
- **Dòng 30.** `status`. Ai gọi: [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`LabelCleanupJob.run`](../graphdata/bao-tri.md#labelcleanupjobrun), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`ElementVisibility.alive`](../graphdata/doc.md#elementvisibilityalive), [`SchemaCopyService.isBusy`](dich-vu.md#schemacopyserviceisbusy), [`DraftLabels.isAlive`](luat.md#draftlabelsisalive) và 4 chỗ khác.
- **Dòng 32.** `createTime`. Hiện chưa có chỗ nào gọi qua hợp đồng này.
- **Dòng 35.** `List<String> keys();`: Đỉnh trả về khóa chính, cạnh trả về khóa sắp xếp. Hai tên khác nhau nhưng cùng một luật: đã nằm trong ID thì không sửa được. `keys`. Người làm: [`EdgeLabel.keys`](#edgelabelkeys), [`VertexLabel.keys`](#vertexlabelkeys). Ai gọi: [`LabelFieldsResponse.of`](../graphdata/dich-vu.md#labelfieldsresponseof), [`PropertyValidator.change`](../graphdata/ghi.md#propertyvalidatorchange), [`AccessPathEstimator.coveredKeys`](../query/ke-hoach.md#accesspathestimatorcoveredkeys), [`SchemaDraft.withNullableProperties`](luat.md#schemadraftwithnullableproperties), [`Schema.without`](#schemawithout).
- **Dòng 38.** `with`. Người làm: [`EdgeLabel.with`](#edgelabelwith), [`VertexLabel.with`](#vertexlabelwith). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaDraft.startRemoving`](luat.md#schemadraftstartremoving), [`Label.with`](#labelwith-3), [`Schema.without`](#schemawithout).
- **Dòng 40.** `with`. Người làm: [`EdgeLabel.with`](#edgelabelwith-2), [`VertexLabel.with`](#vertexlabelwith-2). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel).

### `Label.with (3)`

*Ai gọi: [`DraftLabels.setIndexStatus`](luat.md#draftlabelssetindexstatus), [`DraftLabels.dropIndex`](luat.md#draftlabelsdropindex), [`SchemaDraft.addIndex`](luat.md#schemadraftaddindex-2), [`SchemaViews.withoutDeletedIndexes`](dich-vu.md#schemaviewswithoutdeletedindexes).*

```java 42
default Label with(List<Index> indexes) {
    return with(properties(), indexes, style(), status());
}
```

- **Dòng 43.** [`Label.with`](#labeljava): Bản sao với những phần sửa được đã thay.

### `Label.property`

*Ai gọi: [`GraphText.vertex`](../ai/tra-loi.md#graphtextvertex), [`ExistingVertexFinder.free`](../ai/rut-trich.md#existingvertexfinderfree), [`ProposalReviewService.edit`](../ai/rut-trich.md#proposalreviewserviceedit), [`ProposalMerger.vertex`](../ai/rut-trich.md#proposalmergervertex), [`ProposalValidator.values`](../ai/rut-trich.md#proposalvalidatorvalues), [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse) và 26 chỗ khác. Kiểm thử gọi thẳng: `ElementTest`, `GraphPlannerTest`, `DatabaseImportApiTest`, `SchemaDraftTest`.*

```java 46
default Optional<Property> property(String name) {
    // Được gọi cho từng thuộc tính của từng đỉnh, cạnh, nên dùng vòng lặp thường cho nhanh.
    for (Property property : properties()) {
        if (property.name().equals(name)) {
            return Optional.of(property);
        }
    }
    return Optional.empty();
}
```

- **Dòng 48.** `for (Property property : properties())`: Chỗ khác trong dự án hay dùng `stream()`. Ở đây chủ ý dùng vòng lặp thường, vì hàm chạy cho từng thuộc tính của từng đỉnh, mỗi lần tạo một stream là một lần xin bộ nhớ. `for (kiểu x : danh sách)`: đi qua từng phần tử.
- **Dòng 50.** `of` của `Optional`: gói một giá trị chắc chắn có.
- **Dòng 53.** `empty` của `Optional`: "không có gì", thay cho null.

### `Label.index`

*Ai gọi: [`UniqueConstraintChecker.check`](../graphdata/chi-muc.md#uniqueconstraintcheckercheck), [`IndexBuildJob.run`](../graphdata/bao-tri.md#indexbuildjobrun), [`DraftLabels.owningIndex`](luat.md#draftlabelsowningindex-2).*

```java 56
default Optional<Index> index(long id) {
    return propertyIndexes().stream().filter(index -> index.id() == id).findFirst();
}
```

- **Dòng 57.** `findFirst` của `Stream`: lấy phần tử đầu tiên, có thể không có. `filter` của `Stream`: chỉ giữ phần tử thỏa điều kiện. `stream` của `Collection`: bắt đầu xử lý từng phần tử theo dây chuyền. `x -> …`: một hàm viết ngay tại chỗ (lambda). Bên trái là thứ nhận vào, bên phải là kết quả.

## `Property.java`

*Record, 9 dòng, `schema/model/Property.java`.*

Một thuộc tính được dùng trong một loại đỉnh hoặc loại cạnh.

Khác [`PropertyKey`](#propertykeyjava): `PropertyKey` là khai báo gốc, còn đây là "loại này có dùng thuộc tính đó, và được để trống hay không". Kiểu dữ liệu được chép sang đây để lúc đọc một triệu đỉnh khỏi phải tra ngược về khai báo gốc.

### Khai báo

```java 4
public record Property(
        String name, boolean nullable, PropertyKey.DataType dataType, PropertyKey.Cardinality cardinality) {
```

### `Property.single`

*Ai gọi: [`ProposalMerger.vertex`](../ai/rut-trich.md#proposalmergervertex), [`CategoryColumn.fits`](../algorithm/giong-nhau.md#categorycolumnfits), [`NumberColumn.fits`](../algorithm/giong-nhau.md#numbercolumnfits), [`Condition.typed`](../graphdata/kieu.md#conditiontyped), [`Merge.fits`](../graphdata/kieu.md#mergefits), [`RowWriter.convert`](../ingest/nap.md#rowwriterconvert) và 7 chỗ khác.*

```java 6
public boolean single() {
    return cardinality == PropertyKey.Cardinality.SINGLE;
}
```

## `PropertyKey.java`

*Record, 102 dòng, `schema/model/PropertyKey.java`.*

Khai báo một thuộc tính. `id` là số hiệu ghi xuống RocksDB.

Vì sao thuộc tính được khai riêng, không khai bên trong loại đỉnh? Vì nhiều loại dùng chung một thuộc tính. `ten` của khách hàng và `ten` của chi nhánh cùng là chữ. Khai một lần thì chắc chắn cùng kiểu, và câu truy vấn so sánh được hai bên.

- `aggregateType`: ghi thêm một lần nữa vào cùng đỉnh, cùng cạnh thì gộp với giá trị đang có thế nào
- `writeType`: dữ liệu thường, hay kết quả do một chương trình tính ở ngoài ghi vào
- `userData`: thông tin tự đặt, máy chủ chỉ hiểu `DEFAULT`

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Map` (bảng tra từ khóa ra giá trị).

### Khai báo

```java 13
public record PropertyKey(
        long id,
        String name,
        DataType dataType,
        Cardinality cardinality,
        AggregateType aggregateType,
        WriteType writeType,
        Map<String, Object> userData,
        LocalDateTime createTime) {
    /**
     * Tên của giá trị mặc định trong {@link #userData}: đỉnh, cạnh không có thuộc tính này thì coi như có giá trị đó.
     */
    public static final String DEFAULT = "~default_value";
```

- **Dòng 25.** `DEFAULT = "~default_value"`: Dấu `~` ở đầu là quy ước của cả dự án: tên bắt đầu bằng `~` là của hệ thống. Người dùng không đặt được tên như vậy, nên không bao giờ trùng.

### `PropertyKey (tạo)`

Khai báo lưu từ bản trước không có ba phần này.

*Ai gọi: [`SchemaDraft.addPropertyKey`](luat.md#schemadraftaddpropertykey), [`PropertyKey.with`](#propertykeywith). Kiểm thử gọi thẳng: `ConditionTextTest`.*

```java 28
public PropertyKey {
    aggregateType = aggregateType == null ? AggregateType.NONE : aggregateType;
    writeType = writeType == null ? WriteType.OLTP : writeType;
    userData = Values.fixed(userData);
}
```

- **Dòng 29.** `aggregateType = aggregateType == null`: Dữ liệu JSON cũ trong SQL không có trường này, đọc lên là null. Đổi null thành giá trị "không gộp" ngay ở cửa vào, mọi nơi khác khỏi phải kiểm. `điều kiện ? a : b`: đúng thì lấy `a`, sai thì lấy `b`.
- **Dòng 31.** `userData = Values.fixed(userData);`: Chép ra một bản khóa lại. Không có dòng này thì người gọi còn giữ `Map` gốc, sửa nó là sửa luôn schema mà mọi luồng đang dùng chung.

### `PropertyKey.with`

*Ai gọi: [`SchemaDraft.changePropertyKey`](luat.md#schemadraftchangepropertykey).*

```java 34
public PropertyKey with(Map<String, Object> userData) {
    return new PropertyKey(id, name, dataType, cardinality, aggregateType, writeType, userData, createTime);
}
```

- **Dòng 35.** [`PropertyKey`](#propertykey-tạo): Khai báo lưu từ bản trước không có ba phần này.

### `PropertyKey.defaultValue`

Giá trị mặc định, đã đúng kiểu. Null nếu không có.

Ví dụ: `trang_thai` có giá trị mặc định `"hoat_dong"`. Một triệu tài khoản cũ chưa có thuộc tính này vẫn được coi là đang hoạt động, mà không phải ghi lại một triệu đỉnh.

*Ai gọi: [`SchemaDraft.changePropertyKey`](luat.md#schemadraftchangepropertykey), [`Schema`](#schema-tạo).*

```java 39
public Object defaultValue() {
    return Values.parse(new Property(name, true, dataType, cardinality), userData.get(DEFAULT));
}
```

- **Dòng 40.** [`Values.parse`](#valuesparse): Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.

### `PropertyKey.WriteType`

Giá trị này do ai ghi: người dùng, hay kết quả thuật toán.

```java 44
public enum WriteType {
    /** Dữ liệu thường, nằm trong đỉnh hoặc cạnh của những loại có dùng tới thuộc tính này. */
    OLTP,
    /** Kết quả tính toán, gắn được vào đỉnh của mọi loại. Chỉ để đọc. */
    OLAP_COMMON,
    /** Như trên, tìm được theo giá trị bằng nhau. */
    OLAP_SECONDARY,
    /** Như trên, tìm được cả theo khoảng. */
    OLAP_RANGE
}
```

### `PropertyKey.AggregateType`

Ghi thêm vào một thuộc tính đã có giá trị thì được gì: thay mới, lấy lớn nhất, cộng dồn…

Ví dụ `so_lan` có cách gộp `SUM`: ghi đỉnh An với `so_lan = 1` ba lần thì được 3, không phải 1. Rất hợp với dữ liệu chảy vào liên tục từ Kafka.

```java 56
public enum AggregateType {
    /** Giá trị mới thay giá trị cũ. */
    NONE,
    MAX,
    MIN,
    SUM,
    /** Giữ giá trị được ghi đầu tiên. */
    OLD,
    /** Gộp hai tập hợp. */
    SET,
    /** Nối hai danh sách. */
    LIST
}
```

### `PropertyKey.DataType`

Kiểu của giá trị.

```java 71
public enum DataType {
    TEXT,
    BOOLEAN,
    BYTE,
    INT,
    LONG,
    FLOAT,
    DOUBLE,
    DATE,
    UUID,
    BLOB;
```

### `PropertyKey.DataType.number`

*Ai gọi: [`PropertyRules.checkAggregate`](luat.md#propertyrulescheckaggregate).*

```java 83
public boolean number() {
    return ordered() && this != DATE;
}
```

- **Dòng 84.** `ordered() && this != DATE`: Mọi kiểu có thứ tự trừ ngày thì là số. Viết dựa vào hàm kia để hai danh sách không lệch nhau.

### `PropertyKey.DataType.ordered`

Kiểu có thứ tự lớn nhỏ, dùng được cho câu hỏi "trong khoảng".

*Ai gọi: [`NumberColumn.fits`](../algorithm/giong-nhau.md#numbercolumnfits), [`AlgorithmRun.load`](../algorithm/may-toan-do-thi.md#algorithmrunload), [`LimitedGraphSession.condition`](../execution/hop-dong.md#limitedgraphsessioncondition), [`IndexAdvisor.type`](../query/ke-hoach.md#indexadvisortype), [`IndexRules.checkFieldsFitType`](luat.md#indexrulescheckfieldsfittype), [`PropertyRules.checkAggregate`](luat.md#propertyrulescheckaggregate) và 2 chỗ khác.*

```java 88
public boolean ordered() {
    return switch (this) {
        case BYTE, INT, LONG, FLOAT, DOUBLE, DATE -> true;
        case TEXT, BOOLEAN, UUID, BLOB -> false;
    };
}
```

- **Dòng 89.** `return switch (this)`: `switch` này không có `default`. Cố ý: thêm một kiểu mới vào enum mà quên ở đây thì **không biên dịch được**. Lỗi lộ ra lúc viết mã, không phải lúc chạy. `switch`: chọn nhánh theo giá trị hoặc theo kiểu. Dạng `case … ->` không chảy sang nhánh sau.
- **Dòng 91.** `TEXT, BOOLEAN`: Mười kiểu. `BLOB` là dữ liệu nhị phân, viết trong JSON dưới dạng base64.

### `PropertyKey.Cardinality`

Mỗi đỉnh hoặc cạnh có một giá trị hay nhiều giá trị ở thuộc tính này.

Một thuộc tính giữ được mấy giá trị: đúng một, một danh sách có thứ tự và được trùng, hay một tập không trùng.

```java 97
public enum Cardinality {
    SINGLE,
    LIST,
    SET
}
```

## `Schema.java`

*Lớp, 281 dòng, `schema/model/Schema.java`.*

Toàn bộ khai báo của một đồ thị tại một phiên bản. Không đổi được, nên nhiều luồng dùng chung an toàn.

Đối tượng được đọc nhiều nhất hệ thống: mỗi đỉnh đọc từ đĩa lên đều phải tra vào đây để đổi số hiệu thành tên. Vì vậy mọi thứ được **tính sẵn một lần** trong hàm tạo, về sau chỉ còn tra bảng.

**Mượn từ thư viện**

- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `HashMap` (bảng tra nhanh, không giữ thứ tự), `HashSet` (tập hợp không trùng, không giữ thứ tự), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Set` (tập hợp không trùng).
- Hàm truyền như giá trị: `Supplier` (không nhận gì, trả một thứ, chỉ tính khi được hỏi).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm), `Stream` (xử lý từng phần tử: lọc, đổi, gom).

**Dùng của dự án:** [`Access`](../auth/hop-dong.md#accessjava), [`Access.Action`](../auth/hop-dong.md#accessjava), [`PropertyKey.AggregateType`](#propertykeyjava), [`PropertyKey.WriteType`](#propertykeyjava), [`Names`](../shared/chung.md#namesjava).

### Khai báo

```java 22
public final class Schema {
    private final long version;
    private final Map<String, PropertyKey> properties = new LinkedHashMap<>();
    private final Map<String, VertexLabel> vertexLabels = new LinkedHashMap<>();
    private final Map<String, EdgeLabel> edgeLabels = new LinkedHashMap<>();
    private final Map<Long, PropertyKey> propertyById = new HashMap<>();
    private final Map<Long, VertexLabel> vertexLabelById = new HashMap<>();
    private final Map<Long, EdgeLabel> edgeLabelById = new HashMap<>();
    /** Giá trị mặc định của các thuộc tính, theo loại. Loại nào không có thì không nằm ở đây. */
    private final Map<Long, Map<String, Object>> vertexDefaults = new HashMap<>();

    private final Map<Long, Map<String, Object>> edgeDefaults = new HashMap<>();
    /** Thuộc tính phải gộp với giá trị đang có, theo loại. Loại nào không có thì không nằm ở đây. */
    private final Map<Long, Map<String, AggregateType>> vertexAggregates = new HashMap<>();

    private final Map<Long, Map<String, AggregateType>> edgeAggregates = new HashMap<>();
    private final List<PropertyKey> olap;
    /** Những thuộc tính bị giấu khỏi người đang xem, theo loại. Loại nào không bị giấu gì thì không nằm ở đây. */
    private final Map<Long, Set<String>> hiddenOfVertices = new HashMap<>();

    private final Map<Long, Set<String>> hiddenOfEdges = new HashMap<>();
```

- **Dòng 23.** `private final`: chỉ lớp này thấy, và gán một lần rồi không đổi nữa.
- **Dòng 24.** `Map<String, PropertyKey> properties = new LinkedHashMap<>()`: `LinkedHashMap` nhớ thứ tự thêm vào, nên danh sách trên màn hình không nhảy lung tung.
- **Dòng 27.** `Map<Long, PropertyKey> propertyById`: Cùng dữ liệu, tra theo số. Đọc từ đĩa thì chỉ có số, đọc câu truy vấn thì chỉ có tên, nên cần cả hai bảng.
- **Dòng 38.** `olap`: danh sách có thứ tự.

### `Schema (tạo)`

*Ai gọi: [`SchemaTemplateService.checked`](dich-vu.md#schematemplateservicechecked), [`SchemaDraft.schema`](luat.md#schemadraftschema), [`Schema.only`](#schemaonly), [`SchemaStorage.toSchema`](dich-vu.md#schemastoragetoschema). Kiểm thử gọi thẳng: `SplitterTest`, `FileTablesTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 44
public Schema(
        long version,
        Collection<PropertyKey> properties,
        Collection<VertexLabel> vertexLabels,
        Collection<EdgeLabel> edgeLabels) {
    this.version = version;
    this.olap = properties.stream()
            .filter(key -> key.writeType() != WriteType.OLTP)
            .toList();
    properties.forEach(key -> {
        this.properties.put(key.name(), key);
        propertyById.put(key.id(), key);
    });
    vertexLabels.forEach(label -> {
        this.vertexLabels.put(label.name(), label);
        vertexLabelById.put(label.id(), label);
    });
    edgeLabels.forEach(label -> {
        this.edgeLabels.put(label.name(), label);
        edgeLabelById.put(label.id(), label);
    });
    for (PropertyKey key : properties) {
        Object value = key.defaultValue();
        boolean aggregates = key.aggregateType() != AggregateType.NONE;
        if (value == null && !aggregates) {
            continue;
        }
        everyLabel().stream()
                .filter(label -> label.property(key.name()).isPresent())
                .forEach(label -> {
                    boolean edge = label instanceof EdgeLabel;
                    if (value != null) {
                        of(edge ? edgeDefaults : vertexDefaults, label).put(key.name(), value);
                    }
                    if (aggregates) {
                        of(edge ? edgeAggregates : vertexAggregates, label).put(key.name(), key.aggregateType());
                    }
                });
    }
}
```

- **Dòng 49.** `this.x = x`: cất tham số vào trường cùng tên của đối tượng.
- **Dòng 52.** `toList` của `Stream`: gom kết quả thành danh sách không sửa được.
- **Dòng 53.** `forEach` của `Iterable`: làm một việc với từng phần tử. `x -> { … }`: hàm viết tại chỗ, có nhiều dòng.
- **Dòng 66.** `Object value`: Có giá trị thì là chuỗi hoặc số do người dùng viết. Null thì là từ hoặc dấu. Nhờ vậy `'create'` trong nháy không bị nhầm với lệnh `create`.
- **Dòng 69.** `continue`: bỏ qua phần còn lại, sang phần tử kế.
- **Dòng 71.** [`Schema.everyLabel`](#schemaeverylabel): Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa.
- **Dòng 72.** `isPresent` của `Optional`: có giá trị không.
- **Dòng 73.** `forEach` của `Stream`: làm một việc với từng phần tử.

### `Schema.of`

*Ai gọi: [`Schema`](#schema-tạo).*

```java 85
private static <T> Map<String, T> of(Map<Long, Map<String, T>> all, Label label) {
    return all.computeIfAbsent(label.id(), id -> new HashMap<>());
}
```

- **Dòng 86.** `computeIfAbsent` của `Map`: chưa có thì tạo rồi cất vào, có rồi thì trả về luôn. [`Label.id`](#labeljava): Số hiệu ghi xuống RocksDB.

### `Schema.defaults`

Giá trị mà đỉnh hoặc cạnh loại này được coi là có khi thiếu thuộc tính: tên thuộc tính → giá trị đúng kiểu.

*Ai gọi: [`LazyProperties`](../graphdata/ma-hoa.md#lazyproperties-tạo), [`PropertyValidator.combine`](../graphdata/ghi.md#propertyvalidatorcombine), [`WriteContext.fresh`](../graphdata/ghi.md#writecontextfresh). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 90
public Map<String, Object> defaults(Label label) {
    return (label instanceof EdgeLabel ? edgeDefaults : vertexDefaults).getOrDefault(label.id(), Map.of());
}
```

- **Dòng 91.** `getOrDefault` của `Map`: lấy theo khóa, không có thì dùng giá trị thay thế. `of` của `Map`: bảng tra ghi sẵn, không sửa được. Không nhận null.

### `Schema.aggregates`

Những thuộc tính của loại này mà ghi thêm lần nữa thì phải gộp với giá trị đang có: tên thuộc tính → cách gộp.

*Ai gọi: [`PropertyMerger.onto`](../graphdata/ghi.md#propertymergeronto), [`PropertyMerger.aggregate`](../graphdata/ghi.md#propertymergeraggregate). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 97
public Map<String, AggregateType> aggregates(Label label) {
    return (label instanceof EdgeLabel ? edgeAggregates : vertexAggregates).getOrDefault(label.id(), Map.of());
}
```

### `Schema.hidden`

Những thuộc tính của loại này mà người đang xem không được biết. Chỉ khác rỗng ở bản do `only` tạo ra.

*Ai gọi: [`ElementVisibility.show`](../graphdata/doc.md#elementvisibilityshow), [`PropertyMerger.onto`](../graphdata/ghi.md#propertymergeronto), [`WritePermissions.write`](../graphdata/ghi.md#writepermissionswrite), [`WritePermissions.create`](../graphdata/ghi.md#writepermissionscreate).*

```java 102
public Set<String> hidden(Label label) {
    return (label instanceof EdgeLabel ? hiddenOfEdges : hiddenOfVertices).getOrDefault(label.id(), Set.of());
}
```

- **Dòng 103.** `of` của `Set`: tập hợp ghi sẵn, không sửa được.

### `Schema.version`

*Ai gọi: [`GraphSessions.writing`](../graphdata/phien.md#graphsessionswriting), [`CurrentStore.useLatestSchema`](../graphdata/ma-hoa.md#currentstoreuselatestschema), [`SchemaReader.read`](dich-vu.md#schemareaderread). Kiểm thử gọi thẳng: `SchemaJobsTest`.*

```java 106
public long version() {
    return version;
}
```

### `Schema.parentOf`

Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha.

*Ai gọi: [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse), [`ElementCodec.edgesOf`](../graphdata/ma-hoa.md#elementcodecedgesof), [`EdgeWriter.id`](../graphdata/ghi.md#edgewriterid-2).*

```java 111
public long parentOf(Label label) {
    return label instanceof EdgeLabel edge && edge.parentLabel() != null
            ? edgeLabel(edge.parentLabel()).id()
            : label.id();
}
```

- **Dòng 112.** `x instanceof Kiểu tên`: hỏi `x` có phải kiểu đó không, đúng thì đặt luôn tên để dùng.

### `Schema.properties`

*Ai gọi: [`QuotedNames.fix`](../ai/viet-cau.md#quotednamesfix), [`PlanWriter`](../ingest/tu-bang.md#planwriter-tạo), [`SemanticChecker.isId`](../query/cu-phap.md#semanticcheckerisid), [`Procedure`](../query/cu-phap.md#procedurejava), [`SchemaDraft`](luat.md#schemadraft-tạo), [`SchemaStorage.rowsOf`](dich-vu.md#schemastoragerowsof) và 2 chỗ khác. Kiểm thử gọi thẳng: `SchemaJobsTest`, `GraphPlannerTest`, `FileImportApiTest`.*

```java 117
public List<PropertyKey> properties() {
    return List.copyOf(properties.values());
}
```

- **Dòng 118.** `copyOf` của `List`: chép ra một danh sách không sửa được, để người ngoài sửa bản gốc cũng không ảnh hưởng.

### `Schema.vertexLabels`

Mọi loại đỉnh, trừ loại đang bị xóa.

*Ai gọi: [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`SchemaExamples.write`](../ai/viet-cau.md#schemaexampleswrite), [`SchemaText.write`](../ai/viet-cau.md#schematextwrite-2), [`ExistingVertexFinder.in`](../ai/rut-trich.md#existingvertexfinderin), [`ExtractionService.checkSchema`](../ai/rut-trich.md#extractionservicecheckschema), [`ProposalWriter.reserve`](../ai/rut-trich.md#proposalwriterreserve) và 33 chỗ khác. Kiểm thử gọi thẳng: `ExtractTest`, `SchemaJobsTest`, `GraphPlannerTest`, `BackupTest` và 1 lớp khác.*

```java 122
public List<VertexLabel> vertexLabels() {
    return vertexLabels.values().stream()
            .filter(label -> label.status() != Status.DELETING)
            .toList();
}
```

### `Schema.edgeLabels`

Mọi loại cạnh, trừ loại đang bị xóa.

*Ai gọi: [`SurroundingsCollector`](../ai/tra-loi.md#surroundingscollector-tạo), [`ValueSamples.read`](../ai/viet-cau.md#valuesamplesread), [`OneStepQuestion.answer`](../ai/viet-cau.md#onestepquestionanswer), [`OneStepQuestion.along`](../ai/viet-cau.md#onestepquestionalong), [`SchemaExamples.closest`](../ai/viet-cau.md#schemaexamplesclosest), [`SchemaExamples.ties`](../ai/viet-cau.md#schemaexamplesties) và 32 chỗ khác.*

```java 129
public List<EdgeLabel> edgeLabels() {
    return edgeLabels.values().stream()
            .filter(label -> label.status() != Status.DELETING)
            .toList();
}
```

### `Schema.olap`

Những thuộc tính không thuộc loại đỉnh nào mà do chương trình tính toán ghi vào.

*Ai gọi: [`OlapProperties.plan`](../graphdata/chi-muc.md#olappropertiesplan), [`ShownResults.of`](../graphdata/chi-muc.md#shownresultsof), [`ElementMatcher.olap`](../graphdata/doc.md#elementmatcherolap), [`ElementRowWriter.removeVertex`](../graphdata/ghi.md#elementrowwriterremovevertex), [`VertexWriter.writeOlap`](../graphdata/ghi.md#vertexwriterwriteolap). Kiểm thử gọi thẳng: `OlapTest`.*

```java 136
public List<PropertyKey> olap() {
    return olap;
}
```

### `Schema.property`

*Ai gọi: [`AlgorithmParameters.numberProperty`](../algorithm/dich-vu.md#algorithmparametersnumberproperty), [`AlgorithmParameters.conditions`](../algorithm/dich-vu.md#algorithmparametersconditions), [`AlgorithmRun.load`](../algorithm/may-toan-do-thi.md#algorithmrunload), [`ElementCodec.content`](../graphdata/ma-hoa.md#elementcodeccontent), [`VertexWriter.writeOlap`](../graphdata/ghi.md#vertexwriterwriteolap), [`SemanticChecker.property`](../query/cu-phap.md#semanticcheckerproperty) và 9 chỗ khác. Kiểm thử gọi thẳng: `SchemaJobsTest`, `SchemaDraftTest`.*

```java 140
public PropertyKey property(String name) {
    PropertyKey key = properties.get(name);
    if (key == null) {
        throw missing("Chưa khai báo thuộc tính '%s'%s", name, Names.hint(name, properties.keySet()));
    }
    return key;
}
```

- **Dòng 143.** [`Names.hint`](../shared/chung.md#nameshint): Lời gợi ý khi gõ tên không có: ".

### `Schema.vertexLabel`

*Ai gọi: [`GraphSearch.around`](../ai/tra-loi.md#graphsearcharound-3), [`GraphSearch.called`](../ai/tra-loi.md#graphsearchcalled), [`GraphText.vertex`](../ai/tra-loi.md#graphtextvertex), [`GraphText.name`](../ai/tra-loi.md#graphtextname), [`GraphText.key`](../ai/tra-loi.md#graphtextkey), [`OneStepQuestion.answer`](../ai/viet-cau.md#onestepquestionanswer) và 47 chỗ khác. Kiểm thử gọi thẳng: `ExtractTest`, `ElementTest`, `SchemaJobsTest`, `RandomOperationsTest` và 5 lớp khác.*

```java 148
public VertexLabel vertexLabel(String name) {
    return alive(vertexLabels.get(name), "đỉnh", name, this::vertexLabels);
}
```

- **Dòng 149.** [`Schema.vertexLabels`](#schemavertexlabels): Mọi loại đỉnh, trừ loại đang bị xóa. `A::b`: đưa chính hàm `b` của `A` đi làm tham số, viết gọn cho `x -> x.b()`.

### `Schema.edgeLabel`

*Ai gọi: [`ProposalReviewService.edit`](../ai/rut-trich.md#proposalreviewserviceedit), [`ProposalValidator.edge`](../ai/rut-trich.md#proposalvalidatoredge), [`AlgorithmParameters.edgeLabel`](../algorithm/dich-vu.md#algorithmparametersedgelabel), [`AlgorithmParameters.edgeLabels`](../algorithm/dich-vu.md#algorithmparametersedgelabels), [`VertexProfile.note`](../algorithm/giong-nhau.md#vertexprofilenote), [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges) và 27 chỗ khác. Kiểm thử gọi thẳng: `MergeTest`, `GraphPlannerTest`, `SchemaDraftTest`.*

```java 152
public EdgeLabel edgeLabel(String name) {
    return alive(edgeLabels.get(name), "cạnh", name, this::edgeLabels);
}
```

- **Dòng 153.** [`Schema.edgeLabels`](#schemaedgelabels): Mọi loại cạnh, trừ loại đang bị xóa.

### `Schema.family`

Các loại con của một loại cha; loại thường thì trả về chính nó.

*Ai gọi: [`AlgorithmParameters.edgeLabels`](../algorithm/dich-vu.md#algorithmparametersedgelabels), [`LimitedGraphSession.countEdges`](../execution/hop-dong.md#limitedgraphsessioncountedges), [`EdgeReader.labels`](../graphdata/doc.md#edgereaderlabels), [`CypherSchemaCheck.family`](../query/cu-phap.md#cypherschemacheckfamily), [`CountPlan.edges`](../query/ke-hoach.md#countplanedges), [`PlanDraft.familyOf`](../query/ke-hoach.md#plandraftfamilyof) và 4 chỗ khác. Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 157
public List<EdgeLabel> family(EdgeLabel label) {
    if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
        return List.of(label);
    }
    return edgeLabels().stream()
            .filter(child -> label.name().equals(child.parentLabel()))
            .toList();
}
```

- **Dòng 159.** `of` của `List`: danh sách ghi sẵn, không sửa được.

### `Schema.property (2)`

Tìm theo số hiệu, kể cả loại đang bị xóa. Trả về null nếu không còn.

*Ai gọi: [`LazyProperties.read`](../graphdata/ma-hoa.md#lazypropertiesread).*

```java 167
public PropertyKey property(long id) {
    return propertyById.get(id);
}
```

### `Schema.vertexLabel (2)`

*Ai gọi: [`SchemaJob.Target.find`](../graphdata/bao-tri.md#schemajobtargetfind), [`ElementVisibility.readable`](../graphdata/doc.md#elementvisibilityreadable), [`ElementCodec.vertex`](../graphdata/ma-hoa.md#elementcodecvertex), [`VertexWriter.add`](../graphdata/ghi.md#vertexwriteradd), [`SchemaDraft.firstStatus`](luat.md#schemadraftfirststatus). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 171
public VertexLabel vertexLabel(long id) {
    return vertexLabelById.get(id);
}
```

### `Schema.edgeLabel (2)`

*Ai gọi: [`SchemaJob.Target.find`](../graphdata/bao-tri.md#schemajobtargetfind), [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse), [`ElementVisibility.readable`](../graphdata/doc.md#elementvisibilityreadable), [`ElementCodec.edge`](../graphdata/ma-hoa.md#elementcodecedge), [`EdgeWriter.add`](../graphdata/ghi.md#edgewriteradd), [`SchemaDraft.firstStatus`](luat.md#schemadraftfirststatus). Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 175
public EdgeLabel edgeLabel(long id) {
    return edgeLabelById.get(id);
}
```

### `Schema.everyLabel`

Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa.

*Ai gọi: [`QuotedNames.fix`](../ai/viet-cau.md#quotednamesfix), [`ExpirationSweeper.sweepAll`](../graphdata/bao-tri.md#expirationsweepersweepall), [`SchemaChangeListener.resumeCleanups`](../graphdata/bao-tri.md#schemachangelistenerresumecleanups), [`SchemaCopyService.loadSettled`](dich-vu.md#schemacopyserviceloadsettled), [`Schema`](#schema-tạo). Kiểm thử gọi thẳng: `BackupTest`.*

```java 180
public List<Label> everyLabel() {
    return Stream.<Label>concat(vertexLabels.values().stream(), edgeLabels.values().stream())
            .toList();
}
```

- **Dòng 181.** `concat` của `Stream`: nối hai dòng phần tử.

### `Schema.only`

Phần schema mà người có quyền này được biết. Loại cạnh chỉ hiện khi loại đỉnh ở cả hai đầu cũng hiện; thuộc tính chỉ hiện khi có loại nào đang hiện dùng tới nó. Thuộc tính tạo nên ID thì không giấu được, vì nhìn ID là biết.

Hàm giữ bí mật của cả hệ thống. Module khác không cần tự nhớ phải giấu gì: họ nhận một `Schema` đã thiếu sẵn, tra không thấy thì coi như không có.

*Ai gọi: [`ReadContext.of`](../graphdata/doc.md#readcontextof), [`SchemaService.seen`](dich-vu.md#schemaserviceseen).*

```java 189
public Schema only(Access access) {
    if (access.whole(Action.READ)) {
        return this;
    }
    List<VertexLabel> vertices = vertexLabels.values().stream()
            .filter(label -> access.vertex(Action.READ, label.name()))
            .toList();
    Set<String> ends = vertices.stream().map(VertexLabel::name).collect(Collectors.toSet());
    Set<String> edges = new HashSet<>();
    for (EdgeLabel label : edgeLabels.values()) {
        if (label.edgelabelType() == EdgeLabel.Type.PARENT
                || !ends.contains(label.sourceLabel())
                || !ends.contains(label.targetLabel())
                || !access.edge(Action.READ, label.name(), label.parentLabel())) {
            continue;
        }
        edges.add(label.name());
        if (label.parentLabel() != null) {
            edges.add(label.parentLabel());
        }
    }
    List<EdgeLabel> seen = edgeLabels.values().stream()
            .filter(label -> edges.contains(label.name()))
            .toList();
    Map<Long, Set<String>> ofVertices = new HashMap<>();
    Map<Long, Set<String>> ofEdges = new HashMap<>();
    vertices = vertices.stream()
            .map(label -> (VertexLabel) without(label, access.hiddenOfVertex(label.name()), ofVertices))
            .toList();
    seen = seen.stream()
            .map(label ->
                    (EdgeLabel) without(label, access.hiddenOfEdge(label.name(), label.parentLabel()), ofEdges))
            .toList();
    Set<String> used = Stream.<Label>concat(vertices.stream(), seen.stream())
            .flatMap(label -> label.properties().stream())
            .map(Property::name)
            .collect(Collectors.toSet());
    Schema part = new Schema(
            version,
            properties.values().stream()
                    .filter(key -> used.contains(key.name()))
                    .toList(),
            vertices,
            seen);
    part.hiddenOfVertices.putAll(ofVertices);
    part.hiddenOfEdges.putAll(ofEdges);
    return part;
}
```

- **Dòng 190.** `if (access.whole(Action.READ)) {`: Đường tắt cho người được xem hết, tức là phần lớn trường hợp: không chép gì cả.
- **Dòng 196.** `collect` của `Stream`: gom kết quả theo cách nêu trong ngoặc. `map` của `Stream`: đổi từng phần tử thành thứ khác. `toSet` của `Collectors`: gom thành tập hợp không trùng.
- **Dòng 200.** `!ends.contains(label.sourceLabel())`: Không được thấy "Hồ sơ bệnh án" thì cũng không được thấy cạnh dẫn tới nó. Chỉ riêng việc cạnh tồn tại đã là lộ.
- **Dòng 216.** [`Schema.without`](#schemawithout): Loại này sau khi bỏ những thuộc tính bị giấu, và bỏ cả những chỉ mục dùng tới chúng, vì tìm theo chỉ mục cũng là một cách dò ra giá trị. [`Access.hiddenOfVertex`](../auth/hop-dong.md#accesshiddenofvertex): Những thuộc tính của loại đỉnh này mà người này không được xem.
- **Dòng 223.** `flatMap` của `Stream`: mỗi phần tử cho ra nhiều phần tử, nối hết lại thành một dòng.
- **Dòng 233.** `part.hiddenOfVertices.putAll(ofVertices);`: Nhớ lại đã giấu những gì, để lúc người này **ghi** thì không vô tình xóa mất phần họ không nhìn thấy.

### `Schema.without`

Loại này sau khi bỏ những thuộc tính bị giấu, và bỏ cả những chỉ mục dùng tới chúng, vì tìm theo chỉ mục cũng là một cách dò ra giá trị.

*Ai gọi: [`Schema.only`](#schemaonly).*

```java 242
private static Label without(Label label, Set<String> unwanted, Map<Long, Set<String>> hidden) {
    Set<String> gone = label.properties().stream()
            .map(Property::name)
            .filter(name -> unwanted.contains(name) && !label.keys().contains(name))
            .collect(Collectors.toSet());
    if (gone.isEmpty()) {
        return label;
    }
    hidden.put(label.id(), gone);
    return label.with(
            label.properties().stream()
                    .filter(property -> !gone.contains(property.name()))
                    .toList(),
            label.propertyIndexes().stream()
                    .filter(index -> index.fields().stream().noneMatch(gone::contains))
                    .toList(),
            label.style(),
            label.status());
}
```

- **Dòng 245.** `!label.keys().contains(name)`: Khóa chính nằm ngay trong mã đỉnh, giấu cũng vô ích, nên không giấu để người quản trị khỏi tưởng là đã kín.
- **Dòng 251.** [`Label.with`](#labeljava): Bản sao với những phần sửa được đã thay.
- **Dòng 256.** `noneMatch(gone::contains)`: Bỏ cả chỉ mục dính tới thuộc tính bị giấu. Nếu không, thử lần lượt "lương từ 10 tới 20 triệu" xem có ra ai không là đoán được lương. `noneMatch` của `Stream`: có phải không phần tử nào thỏa không.

### `Schema.everyVertexLabel`

*Ai gọi: [`DraftLabels`](luat.md#draftlabels-tạo), [`SchemaStorage.rowsOf`](dich-vu.md#schemastoragerowsof).*

```java 262
public Collection<VertexLabel> everyVertexLabel() {
    return vertexLabels.values();
}
```

### `Schema.everyEdgeLabel`

*Ai gọi: [`DraftLabels`](luat.md#draftlabels-tạo), [`SchemaStorage.rowsOf`](dich-vu.md#schemastoragerowsof).*

```java 266
public Collection<EdgeLabel> everyEdgeLabel() {
    return edgeLabels.values();
}
```

### `Schema.alive`

- `others`: chỉ được hỏi tới khi báo lỗi, vì hàm này chạy cho từng cạnh đọc được

*Ai gọi: [`Schema.vertexLabel`](#schemavertexlabel), [`Schema.edgeLabel`](#schemaedgelabel).*

```java 271
private static <L extends Label> L alive(L label, String kind, String name, Supplier<List<L>> others) {
    if (label == null || label.status() == Status.DELETING) {
        throw missing(
                "Chưa khai báo loại %s '%s'%s",
                kind,
                name,
                Names.hint(name, others.get().stream().map(Label::name).toList()));
    }
    return label;
}
```

- **Dòng 271.** `Supplier<List<L>> others`: Nhận một **hàm sẽ trả về danh sách** thay vì danh sách. Danh sách này chỉ cần khi báo lỗi để gợi ý tên gần giống, còn bình thường không tốn công dựng.

## `Status.java`

*Enum, 12 dòng, `schema/model/Status.java`.*

Trạng thái của một loại hoặc một chỉ mục.

### Khai báo

```java 4
public enum Status {
    /** Chỉ mục đang được dựng từ dữ liệu có sẵn. Lần ghi mới đã ghi vào chỉ mục, nhưng chưa dùng để tìm được. */
    CREATING,
    CREATED,
    /** Đã xóa, dữ liệu đang được dọn ở nền. */
    DELETING,
    /** Dựng không thành, cần dựng lại. */
    INVALID
}
```

## `Values.java`

*Lớp, 200 dòng, `schema/model/Values.java`.*

Đổi giá trị thuộc tính giữa JSON và Java.

Cánh cổng giữa JSON và Java. JSON chỉ có chữ, số, đúng sai. Mọi giá trị người dùng gửi lên đều qua đây một lần, sau đó phần còn lại của hệ thống tin rằng ngày là ngày, số là số.

**Mượn từ thư viện**

- Số chính xác: `BigDecimal` (số thập phân chính xác tuyệt đối).
- Ngày giờ: `LocalDate` (ngày, không có giờ), `LocalDateTime` (ngày và giờ, không có múi giờ), `DateTimeFormatter` (đọc và viết ngày giờ theo mẫu), `DateTimeFormatterBuilder` (ghép một mẫu phức tạp từ nhiều phần), `DateTimeParseException` (chữ không đúng mẫu ngày), `ResolverStyle` (chặt hay lỏng khi gặp ngày như 31/02), `ChronoField` (từng phần của ngày: năm, tháng, giờ), `ChronoUnit` (đơn vị: ngày, giờ, giây).
- Danh sách, bảng tra và tiện ích: `ArrayList` (danh sách co giãn được), `Arrays` (việc với mảng: sắp, so sánh, chép), `Collection` (kiểu chung của danh sách và tập hợp), `Collections` (tiện ích cho danh sách, gồm bản không sửa được), `LinkedHashMap` (bảng tra nhớ thứ tự thêm vào), `LinkedHashSet` (tập hợp nhớ thứ tự thêm vào), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `UUID` (mã ngẫu nhiên không trùng).

**Dùng của dự án:** [`PropertyKey.Cardinality`](#propertykeyjava), [`PropertyKey.DataType`](#propertykeyjava), [`DomainException`](../shared/chung.md#domainexceptionjava).

### Khai báo

```java 29
public final class Values {
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS");
    /** Có hoặc không có phần giờ, có hoặc không có phần nghìn giây. Số nhỏ hơn 10 viết một hay hai chữ số cũng được. */
    private static final DateTimeFormatter READ = new DateTimeFormatterBuilder()
            .appendPattern("uuuu-M-d")
            .optionalStart()
            .appendPattern("[ ]['T']H:m:s")
            .appendFraction(ChronoField.MILLI_OF_SECOND, 0, 3, true)
            .optionalEnd()
            .parseDefaulting(ChronoField.HOUR_OF_DAY, 0)
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    private Values() {}
```

- **Dòng 30.** `ofPattern("uuuu-MM-dd HH:mm:ss.SSS")`: `uuuu` chứ không phải `yyyy`. Với kiểu kiểm chặt, `yyyy` đòi phải nói thêm trước hay sau Công nguyên. `static final`: hằng số, cả lớp dùng chung một giá trị.
- **Dòng 40.** `withResolverStyle(ResolverStyle.STRICT)`: Kiểm chặt: `2026-02-30` là lỗi. Mặc định của Java sẽ lặng lẽ sửa thành 28 tháng 2.

### `Values.fixed`

Bản chép không sửa được, giữ đúng thứ tự. Schema được nhiều luồng dùng chung nên không phần nào của nó được phép đổi.

*Ai gọi: [`EdgeLabel`](#edgelabel-tạo), [`Index`](#index-tạo), [`PropertyKey`](#propertykey-tạo), [`VertexLabel`](#vertexlabel-tạo).*

```java 48
static Map<String, Object> fixed(Map<String, Object> values) {
    return values == null || values.isEmpty() ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
}
```

- **Dòng 49.** `new LinkedHashMap<>(values)`: Không dùng `Map.copyOf` vì hàm đó làm mất thứ tự và cấm giá trị null. `unmodifiableMap` của `Collections`: nhìn được mà không sửa được.

### `Values.fixed (2)`

*Ai gọi: [`EdgeLabel`](#edgelabel-tạo), [`Index`](#index-tạo), [`VertexLabel`](#vertexlabel-tạo).*

```java 52
static <T> List<T> fixed(List<T> items) {
    return items == null ? List.of() : List.copyOf(items);
}
```

### `Values.parse`

Giá trị đúng kiểu của thuộc tính, hoặc null nếu `raw` là trống.

*Ai gọi: [`ProposalMerger.shown`](../ai/rut-trich.md#proposalmergershown), [`ProposalValidator.values`](../ai/rut-trich.md#proposalvalidatorvalues), [`EdgeId.parse`](../graphdata/kieu.md#edgeidparse), [`OlapProperties.write`](../graphdata/chi-muc.md#olappropertieswrite), [`VertexReader.id`](../graphdata/doc.md#vertexreaderid), [`EdgeWriter.id`](../graphdata/ghi.md#edgewriterid) và 6 chỗ khác. Kiểm thử gọi thẳng: `ValuesTest`.*

```java 57
public static Object parse(Property property, Object raw) {
    if (raw == null || raw.equals("") && !(property.single() && property.dataType() == DataType.TEXT)) {
        return null;
    }
    if (property.single()) {
        return parse(property.name(), property.dataType(), raw);
    }
    Collection<Object> parsed =
            property.cardinality() == Cardinality.SET ? new LinkedHashSet<>() : new ArrayList<>();
    for (Object item : itemsOf(raw)) {
        if (item == null) {
            throw bad("Thuộc tính '%s' có phần tử trống", property.name());
        }
        parsed.add(parse(property.name(), property.dataType(), item));
    }
    return parsed.isEmpty() ? null : List.copyOf(parsed);
}
```

- **Dòng 58.** Ô để trống trên màn hình gửi lên chuỗi rỗng. Với số và ngày thì coi là không có. Với chữ thì chuỗi rỗng là một giá trị thật.
- **Dòng 62.** [`Values.parse`](#valuesparse-2): Giá trị đúng kiểu `type`.
- **Dòng 66.** [`Values.itemsOf`](#valuesitemsof): Ô nhập trên màn hình và file CSV chỉ có chữ, nên nhiều giá trị được viết cách nhau bằng dấu phẩy.
- **Dòng 72.** `return parsed.isEmpty() ? null : List.copyOf(parsed);`: Kiểu tập hợp cũng trả về `List` đã bỏ trùng, để phần ghi xuống đĩa chỉ phải xử lý một kiểu.

### `Values.itemsOf`

Ô nhập trên màn hình và file CSV chỉ có chữ, nên nhiều giá trị được viết cách nhau bằng dấu phẩy.

*Ai gọi: [`Values.parse`](#valuesparse).*

```java 76
private static Collection<?> itemsOf(Object raw) {
    if (raw instanceof String text) {
        return Arrays.stream(text.split(",")).map(String::strip).toList();
    }
    return raw instanceof Collection<?> collection ? collection : List.of(raw);
}
```

- **Dòng 78.** `text.split(",")`: Thuộc tính nhiều giá trị nhận cả mảng JSON lẫn chữ cách nhau bằng dấu phẩy, vì ô nhập và file CSV chỉ có chữ. `stream` của `Arrays`: xử lý từng phần tử của mảng theo dây chuyền. `split` của `String`: cắt chuỗi tại dấu ngăn cách. `strip` của `String`: bỏ dấu cách ở hai đầu.

### `Values.parse (2)`

Giá trị đúng kiểu `type`. `name` chỉ để viết câu báo lỗi.

*Ai gọi: [`LimitedGraphSession.comparable`](../execution/hop-dong.md#limitedgraphsessioncomparable), [`Condition.typed`](../graphdata/kieu.md#conditiontyped), [`Ids.parse`](../graphdata/kieu.md#idsparse), [`Ids.unmark`](../graphdata/kieu.md#idsunmark), [`CypherValues.date`](../query/gia-tri.md#cyphervaluesdate), [`SearchStrategy.fit`](../query/gremlin.md#searchstrategyfit-2) và 1 chỗ khác. Kiểm thử gọi thẳng: `ValuesTest`.*

```java 84
public static Object parse(String name, DataType type, Object raw) {
    try {
        return switch (type) {
            case TEXT -> (String) raw;
            case BOOLEAN -> raw instanceof Boolean flag ? flag : flag((String) raw);
            case BYTE -> (byte) whole(raw, Byte.MIN_VALUE, Byte.MAX_VALUE);
            case INT -> (int) whole(raw, Integer.MIN_VALUE, Integer.MAX_VALUE);
            case LONG -> whole(raw, Long.MIN_VALUE, Long.MAX_VALUE);
            case FLOAT -> (float) real(raw, Float.MAX_VALUE);
            case DOUBLE -> real(raw, Double.MAX_VALUE);
            case DATE -> date(raw);
            case UUID -> raw instanceof UUID id ? id : uuid((String) raw);
            case BLOB ->
                raw instanceof byte[] bytes ? bytes : Base64.getDecoder().decode((String) raw);
        };
    } catch (ArithmeticException e) {
        throw bad("'%s': %s nằm ngoài khoảng của kiểu %s", name, raw, type);
    } catch (ClassCastException | IllegalArgumentException | DateTimeParseException e) {
        throw wrong(name, type, raw);
    }
}
```

- **Dòng 89.** [`Values.whole`](#valueswhole): Số nguyên trong khoảng cho phép.
- **Dòng 99.** `catch`: bắt lỗi đúng kiểu này để xử lý, thay vì để nó làm hỏng cả việc.

### `Values.flag`

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 106
private static boolean flag(String text) {
    return switch (text) {
        case "true" -> true;
        case "false" -> false;
        default -> throw new IllegalArgumentException();
    };
}
```

### `Values.date`

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 114
private static LocalDateTime date(Object raw) {
    return switch (raw) {
        case LocalDateTime time -> time.truncatedTo(ChronoUnit.MILLIS);
        case LocalDate day -> day.atStartOfDay();
        default -> LocalDateTime.parse((String) raw, READ);
    };
}
```

- **Dòng 116.** `truncatedTo` của `LocalDateTime`: cắt bỏ phần nhỏ hơn đơn vị này.

### `Values.show`

Dạng trả ra JSON.

*Ai gọi: [`ProposalWriter.text`](../ai/rut-trich.md#proposalwritertext), [`ProposalMerger.recognize`](../ai/rut-trich.md#proposalmergerrecognize), [`ProposalMerger.shown`](../ai/rut-trich.md#proposalmergershown), [`AlgorithmService.show`](../algorithm/dich-vu.md#algorithmserviceshow), [`AlgorithmService.cells`](../algorithm/dich-vu.md#algorithmservicecells), [`AlgorithmService.name`](../algorithm/dich-vu.md#algorithmservicename) và 16 chỗ khác. Kiểm thử gọi thẳng: `MergeTest`, `CypherTest`, `ValuesTest`.*

```java 123
public static Object show(Object value) {
    return switch (value) {
        case LocalDateTime time -> SHOWN.format(time);
        case UUID id -> id.toString();
        case byte[] bytes -> Base64.getEncoder().encodeToString(bytes);
        case List<?> items -> items.stream().map(Values::show).toList();
        case null, default -> value;
    };
}
```

- **Dòng 129.** `case null, default -> value;`: Chữ, số, đúng sai thì JSON viết được luôn, và null cũng để nguyên. Phải viết rõ `case null`, nếu không `switch` gặp null sẽ ném lỗi.

### `Values.text`

Dạng chữ, dùng trong ID.

*Ai gọi: [`EdgeId.sortText`](../graphdata/kieu.md#edgeidsorttext), [`Ids.primary`](../graphdata/kieu.md#idsprimary), [`ChangeRecorder.change`](../graphdata/bao-tri.md#changerecorderchange).*

```java 134
public static String text(Object value) {
    return String.valueOf(show(value));
}
```

- **Dòng 135.** [`Values.show`](#valuesshow): Dạng trả ra JSON.

### `Values.wrong`

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 138
private static DomainException wrong(String name, DataType type, Object raw) {
    String shown = raw.toString();
    return bad(
            "'%s' phải là %s, nhưng nhận được '%s'",
            name, words(type), shown.length() > 50 ? shown.substring(0, 50) + "…" : shown);
}
```

- **Dòng 142.** [`Values.words`](#valueswords): Người nhập dữ liệu chưa chắc biết INT hay DATE là gì.

### `Values.words`

Người nhập dữ liệu chưa chắc biết INT hay DATE là gì.

Tên kiểu dữ liệu cho câu báo lỗi: "Thuộc tính 'tuổi' phải là số nguyên không quá 2,1 tỷ (INT)". Có cả lời cho người thường và tên kỹ thuật trong ngoặc.

*Ai gọi: [`Values.wrong`](#valueswrong).*

```java 146
private static String words(DataType type) {
    return switch (type) {
        case TEXT -> "chữ (TEXT)";
        case BOOLEAN -> "true hoặc false (BOOLEAN)";
        case BYTE -> "số nguyên từ -128 tới 127 (BYTE)";
        case INT -> "số nguyên không quá 2,1 tỷ (INT)";
        case LONG -> "số nguyên (LONG)";
        case FLOAT, DOUBLE -> "số (" + type + ")";
        case DATE -> "ngày, viết như 2026-01-31 (DATE)";
        case UUID -> "mã UUID";
        case BLOB -> "dữ liệu viết bằng base64 (BLOB)";
        default -> type.name();
    };
}
```

- **Dòng 154.** `case DATE -> "ngày, viết như 2026-01-31 (DATE)";`: Kèm ví dụ viết đúng.

### `Values.whole`

Số nguyên trong khoảng cho phép. Có phần lẻ hoặc vượt khoảng thì báo lỗi chứ không cắt bớt.

Người dùng gõ `3.5` cho kiểu số nguyên thì **báo lỗi**, không cắt thành 3. Sai lệch âm thầm nguy hiểm hơn một câu báo lỗi.

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 162
private static long whole(Object raw, long least, long most) {
    BigDecimal number = decimal(raw);
    // So sánh trước, vì đổi một số như 1e999999999 thành số nguyên sẽ ngốn hết bộ nhớ.
    if (number.compareTo(BigDecimal.valueOf(least)) < 0 || number.compareTo(BigDecimal.valueOf(most)) > 0) {
        throw new ArithmeticException();
    }
    if (number.signum() != 0 && number.stripTrailingZeros().scale() > 0) {
        throw new IllegalArgumentException();
    }
    return number.longValue();
}
```

- **Dòng 166.** `new ArithmeticException()`: Dùng loại lỗi riêng để hàm `parse` phân biệt được hai câu báo: "ngoài khoảng" và "sai kiểu".
- **Dòng 168.** `number.stripTrailingZeros().scale() > 0`: `3.0` vẫn nhận là 3, vì bỏ số 0 thừa đi thì không còn phần lẻ.

### `Values.real`

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 174
private static double real(Object raw, double most) {
    double number = raw instanceof Double || raw instanceof Float
            ? ((Number) raw).doubleValue()
            : decimal(raw).doubleValue();
    if (!(Math.abs(number) <= most)) {
        throw new ArithmeticException();
    }
    // Cộng 0 để -0.0 thành 0.0, nếu không hai số bằng nhau lại bị coi là khác nhau.
    return number + 0.0;
}
```

- **Dòng 178.** `if (!(Math.abs(number) <= most))`: Viết ngược như vậy để bắt luôn `NaN`. Mọi phép so sánh với `NaN` đều sai, nên `abs > most` sẽ để lọt nó.

### `Values.decimal`

*Ai gọi: [`Values.whole`](#valueswhole), [`Values.real`](#valuesreal).*

```java 185
private static BigDecimal decimal(Object raw) {
    if (raw instanceof Number || raw instanceof String) {
        return new BigDecimal(raw.toString().strip());
    }
    throw new IllegalArgumentException();
}
```

### `Values.uuid`

*Ai gọi: [`Values.parse`](#valuesparse-2).*

```java 192
private static UUID uuid(String text) {
    UUID id = UUID.fromString(text);
    // UUID.fromString nhận cả chuỗi thiếu số, ví dụ "1-1-1-1-1".
    if (!id.toString().equalsIgnoreCase(text)) {
        throw new IllegalArgumentException();
    }
    return id;
}
```

- **Dòng 195.** `equalsIgnoreCase` của `String`: so chuỗi không phân biệt hoa thường.

## `VertexLabel.java`

*Record, 121 dòng, `schema/model/VertexLabel.java`.*

Một loại đỉnh, ví dụ "người" hoặc "công ty": đỉnh loại này có những thuộc tính nào và ID được lấy từ đâu.

Khai báo một loại đỉnh, ví dụ `người`: có những thuộc tính nào, thuộc tính nào làm khóa chính, ID đặt theo cách nào, sống bao lâu, vẽ bằng màu gì.

**Mượn từ thư viện**

- Ngày giờ: `LocalDateTime` (ngày và giờ, không có múi giờ).
- Danh sách, bảng tra và tiện ích: `Collection` (kiểu chung của danh sách và tập hợp), `List` (danh sách có thứ tự), `Map` (bảng tra từ khóa ra giá trị), `Objects` (so sánh, kiểm null an toàn), `Optional` (có thể có, có thể không, thay cho trả về null).
- Xử lý theo dòng: `Collectors` (cách gom kết quả: thành danh sách, bảng tra, nhóm).

**Dùng của dự án:** [`PropertyKey.DataType`](#propertykeyjava).

### Khai báo

```java 13
public record VertexLabel(
        long id,
        String name,
        IdStrategy idStrategy,
        List<Property> properties,
        List<String> primaryKeys,
        List<Index> propertyIndexes,
        boolean openLabelIndex,
        long ttl,
        String ttlStartTime,
        Map<String, Object> style,
        Map<String, Object> userData,
        Status status,
        LocalDateTime createTime)
        implements Label {
```

- **Dòng 13.** `implements`: [`Label`](#labeljava) (Loại đỉnh hoặc loại cạnh).
- **Dòng 20.** `openLabelIndex`: Có giữ danh sách "mọi đỉnh thuộc loại này" không. Bật thì hỏi "mọi tài khoản" chạy nhanh, đổi lại mỗi lần thêm đỉnh ghi thêm một dòng.
- **Dòng 21.** `long ttl`: *Time to live*, thời hạn sống. Ví dụ mã OTP sống 5 phút: `ttl = 300000`.

### `VertexLabel (tạo)`

*Ai gọi: [`SchemaDraft.addVertexLabel`](luat.md#schemadraftaddvertexlabel), [`VertexLabel.with`](#vertexlabelwith), [`VertexLabel.with`](#vertexlabelwith-2).*

```java 28
public VertexLabel {
    properties = Values.fixed(properties);
    primaryKeys = Values.fixed(primaryKeys);
    propertyIndexes = Values.fixed(propertyIndexes);
    style = Values.fixed(style);
    userData = Values.fixed(userData);
}
```

- **Dòng 32.** [`Values.fixed`](#valuesfixed): Bản chép không sửa được, giữ đúng thứ tự.

### `VertexLabel.IdStrategy`

ID của đỉnh lấy từ đâu.

Năm cách đặt mã cho đỉnh: tính từ khóa chính, máy tự sinh, hoặc người dùng tự đưa (chữ, số, UUID). Nên chọn khóa chính khi dữ liệu có sẵn mã riêng.

```java 37
public enum IdStrategy {
    PRIMARY_KEY,
    AUTOMATIC,
    CUSTOMIZE_STRING,
    CUSTOMIZE_NUMBER,
    CUSTOMIZE_UUID
}
```

### `VertexLabel.keys`

*Làm theo lời hứa của [`Label.keys`](#labeljava). Ai gọi: [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices), [`LabelFieldsResponse.of`](../graphdata/dich-vu.md#labelfieldsresponseof), [`PropertyValidator.change`](../graphdata/ghi.md#propertyvalidatorchange), [`AccessPathEstimator.coveredKeys`](../query/ke-hoach.md#accesspathestimatorcoveredkeys), [`SchemaDraft.withNullableProperties`](luat.md#schemadraftwithnullableproperties), [`Schema.without`](#schemawithout).*

```java 45
@Override
public List<String> keys() {
    return primaryKeys;
}
```

- **Dòng 45.** [`@Override`](../annotation.md#override) Hàm này thực hiện đúng một lời hứa của interface hoặc lớp cha.

### `VertexLabel.displayFields`

Các thuộc tính được chọn để hiện tên. Rỗng nếu đỉnh hiện bằng ID.

*Ai gọi: [`GraphSearch.called`](../ai/tra-loi.md#graphsearchcalled), [`GraphText.vertex`](../ai/tra-loi.md#graphtextvertex), [`GraphText.name`](../ai/tra-loi.md#graphtextname), [`SchemaExamples.name`](../ai/viet-cau.md#schemaexamplesname), [`StartVertices.isCalled`](../algorithm/dich-vu.md#startverticesiscalled), [`TypedGraph.vertices`](../algorithm/giong-nhau.md#typedgraphvertices) và 4 chỗ khác. Kiểm thử gọi thẳng: `SchemaDraftTest`.*

```java 51
public List<String> displayFields() {
    return style.get("display_fields") instanceof Collection<?> fields
            ? fields.stream()
                    .map(String::valueOf)
                    .filter(field -> property(field).isPresent())
                    .toList()
            : List.of();
}
```

- **Dòng 52.** `instanceof Collection<?> fields`: `style` là `Map<String, Object>`, nên phải hỏi "nó có đúng là danh sách không" trước khi dùng. Cú pháp này vừa kiểm kiểu vừa đặt tên biến.
- **Dòng 55.** `property(field).isPresent()`: Thuộc tính trong danh sách có thể vừa bị giấu khỏi người đang xem. Lọc đi thì tên hiện lên vẫn đúng mà không lộ gì.

### `VertexLabel.nameField`

Thuộc tính giữ tên gọi, khi loại đỉnh này phân biệt bằng mã chứ không phải bằng tên: nhân viên có mã NV05 tên là Bảo.

Dùng khi người dùng gõ tên mà máy cần biết tìm ở thuộc tính nào: nhân viên có mã `NV05`, người ta gõ "Bảo".

*Ai gọi: [`ExistingVertexFinder.in`](../ai/rut-trich.md#existingvertexfinderin), [`ProposalMerger.vertex`](../ai/rut-trich.md#proposalmergervertex), [`ProposalMerger.create`](../ai/rut-trich.md#proposalmergercreate), [`ProposalMerger.recognize`](../ai/rut-trich.md#proposalmergerrecognize), [`ProposalMerger.isName`](../ai/rut-trich.md#proposalmergerisname), [`ProposalMerger.title`](../ai/rut-trich.md#proposalmergertitle) và 2 chỗ khác.*

```java 64
public Optional<String> nameField() {
    if (idStrategy != IdStrategy.PRIMARY_KEY) {
        return Optional.empty();
    }
    return displayFields().stream()
            .filter(field -> !primaryKeys.contains(field)
                    && property(field)
                            .filter(key -> key.single() && key.dataType() == DataType.TEXT)
                            .isPresent())
            .findFirst();
}
```

- **Dòng 68.** [`VertexLabel.displayFields`](#vertexlabeldisplayfields): Các thuộc tính được chọn để hiện tên.
- **Dòng 71.** `filter` của `Optional`: có và thỏa điều kiện thì giữ, còn lại coi như không có.

### `VertexLabel.nameOf`

Tên của một đỉnh, viết như trên hình vẽ. Rỗng nếu loại này không có thuộc tính nào làm tên.

*Ai gọi: [`AlgorithmService.name`](../algorithm/dich-vu.md#algorithmservicename), [`SimilarSearch.named`](../algorithm/giong-nhau.md#similarsearchnamed).*

```java 77
public String nameOf(Map<String, Object> values) {
    List<String> fields = displayFields().isEmpty() ? primaryKeys : displayFields();
    return fields.stream()
            .map(values::get)
            .filter(Objects::nonNull)
            .map(value -> String.valueOf(Values.show(value)))
            .collect(Collectors.joining(" - "));
}
```

- **Dòng 81.** `nonNull` của `Objects`: khác null.
- **Dòng 82.** [`Values.show`](#valuesshow): Dạng trả ra JSON.
- **Dòng 83.** `Collectors.joining(" - ")`: Hai thuộc tính thì nối bằng gạch: "An - Hà Nội". `joining` của `Collectors`: nối các chuỗi lại, có dấu ngăn cách.

### `VertexLabel.with`

*Làm theo lời hứa của [`Label.with`](#labeljava). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel), [`SchemaDraft.startRemoving`](luat.md#schemadraftstartremoving), [`Label.with`](#labelwith-3), [`Schema.without`](#schemawithout).*

```java 86
@Override
public VertexLabel with(List<Property> properties, List<Index> indexes, Map<String, Object> style, Status status) {
    return new VertexLabel(
            id,
            name,
            idStrategy,
            properties,
            primaryKeys,
            indexes,
            openLabelIndex,
            ttl,
            ttlStartTime,
            style,
            userData,
            status,
            createTime);
}
```

### `VertexLabel.with (2)`

*Làm theo lời hứa của [`Label.with`](#labeljava). Ai gọi: [`SchemaDraft.changeLabel`](luat.md#schemadraftchangelabel).*

```java 104
@Override
public VertexLabel with(long ttl, String ttlStartTime, Map<String, Object> userData) {
    return new VertexLabel(
            id,
            name,
            idStrategy,
            properties,
            primaryKeys,
            propertyIndexes,
            openLabelIndex,
            ttl,
            ttlStartTime,
            style,
            userData,
            status,
            createTime);
}
```

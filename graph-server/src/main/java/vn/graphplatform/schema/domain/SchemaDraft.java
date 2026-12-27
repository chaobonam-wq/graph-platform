package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.domain.SchemaForms.IndexForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.UseForm;
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.event.IndexAdded;
import vn.graphplatform.schema.event.IndexRemoved;
import vn.graphplatform.schema.event.LabelRemoved;
import vn.graphplatform.schema.event.OlapCleared;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Bản nháp của schema trong một lần đổi. Lớp này không biết SQL: tầng {@code application} đọc schema ra thành bản nháp,
 * gọi các hàm ở đây để sửa, rồi lưu lại những phần đã khác.
 *
 * <p>Bản nháp là nơi duy nhất giữ trạng thái: các khai báo, bộ đếm số hiệu và những việc cần báo cho miền khác. Luật
 * nào không cần trạng thái ấy thì nằm ở {@link PropertyRules}, {@link LabelRules}, {@link IndexRules},
 * {@link CommonRules}.
 */
public final class SchemaDraft {
    private final Graph graph;
    /** Schema trước lần đổi này, để biết loại nào vừa mới tạo. */
    private final Schema before;

    private final LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    private final Map<String, PropertyKey> properties = new LinkedHashMap<>();
    private final DraftLabels labels;
    private final List<Object> events = new ArrayList<>();
    private SchemaCounter counter;

    public SchemaDraft(Graph graph, Schema before, SchemaCounter counter) {
        this.graph = graph;
        this.before = before;
        this.counter = counter;
        this.labels = new DraftLabels(before);
        before.properties().forEach(key -> properties.put(key.name(), key));
    }

    // ---- Kết quả của bản nháp ----

    public Schema schema() {
        return new Schema(graph.version(), properties.values(), labels.vertexLabels(), labels.edgeLabels());
    }

    public SchemaCounter counter() {
        return counter;
    }

    /** Những việc cần báo cho miền khác sau khi lưu. */
    public List<Object> events() {
        return events;
    }

    // ---- Thuộc tính ----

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

    /** Đỉnh, cạnh thiếu thuộc tính này vừa đổi giá trị mặc định, nên phải dựng lại chỉ mục thì tìm mới ra chúng. */
    private void rebuildIndexesUsing(String propertyKey) {
        for (Label label : labels.aliveLabels()) {
            List<Index> affected = label.propertyIndexes().stream()
                    .filter(DraftLabels::isAlive)
                    .filter(index -> index.fields().contains(propertyKey))
                    .toList();
            rebuildIndexes(label, affected);
        }
    }

    /** Bỏ mọi giá trị đã ghi của một thuộc tính OLAP. Khai báo thì vẫn còn. */
    public void clearPropertyKey(String name) {
        PropertyKey key = schema().property(name);
        check(
                key.writeType() != WriteType.OLTP,
                "Thuộc tính '%s' là dữ liệu thường, chỉ xóa trắng được thuộc tính OLAP",
                name);
        events.add(new OlapCleared(graph, key));
    }

    /** @param skipUsed thuộc tính đang có loại dùng thì bỏ qua thay vì báo lỗi */
    public void removePropertyKeys(List<String> names, boolean skipUsed) {
        for (String name : names) {
            if (!skipUsed || !isPropertyKeyUsed(name)) {
                removePropertyKey(name);
            }
        }
    }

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

    public boolean hasPropertyKey(String name) {
        return properties.containsKey(name);
    }

    /** Có loại nào đang dùng thuộc tính này không, kể cả loại đang được dọn. */
    public boolean isPropertyKeyUsed(String name) {
        return labels.usingProperty(name).isPresent();
    }

    // ---- Loại đỉnh ----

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

    public void changeVertexLabel(String name, ChangeForm form) {
        changeLabel(schema().vertexLabel(name), form);
    }

    /** @param skipUsed loại đỉnh đang có loại cạnh nối vào thì bỏ qua thay vì báo lỗi */
    public void removeVertexLabels(List<String> names, boolean skipUsed) {
        for (String name : names) {
            if (!skipUsed || !isVertexLabelUsed(name)) {
                removeVertexLabel(name);
            }
        }
    }

    public void removeVertexLabel(String name) {
        VertexLabel label = schema().vertexLabel(name);
        labels.linkedTo(name).ifPresent(user -> {
            throw bad("Loại đỉnh '%s' đang được loại cạnh '%s' dùng", name, user.name());
        });
        startRemoving(label);
    }

    public boolean hasVertexLabel(String name) {
        return labels.hasVertexLabel(name);
    }

    /** Có loại cạnh nào đang nối vào loại đỉnh này không. */
    public boolean isVertexLabelUsed(String name) {
        return labels.linkedTo(name).isPresent();
    }

    // ---- Loại cạnh ----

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

    private void checkEnds(EdgeForm form) {
        if (form.edgelabelType() == EdgeLabel.Type.PARENT) {
            LabelRules.checkParentIsBare(form);
            return;
        }
        check(hasVertexLabel(form.sourceLabel()), "Chưa có loại đỉnh nguồn '%s'", form.sourceLabel());
        check(hasVertexLabel(form.targetLabel()), "Chưa có loại đỉnh đích '%s'", form.targetLabel());
    }

    /** Tên loại cha, hoặc null nếu đây không phải loại con. */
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

    public void changeEdgeLabel(String name, ChangeForm form) {
        changeLabel(schema().edgeLabel(name), form);
    }

    /** Xóa cả cha lẫn con trong một lần thì con đi trước, vì loại cha còn con thì không xóa được. */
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

    public void removeEdgeLabel(String name) {
        EdgeLabel label = schema().edgeLabel(name);
        if (IndexRules.isParent(label)) {
            check(schema().family(label).isEmpty(), "Loại cha '%s' còn loại con", name);
            labels.removeEdgeLabel(name);
        } else {
            startRemoving(label);
        }
    }

    public boolean hasEdgeLabel(String name) {
        return labels.hasEdgeLabel(name);
    }

    // ---- Việc chung của loại đỉnh và loại cạnh ----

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

    /** Thuộc tính của loại, trong đó những thuộc tính {@code form} nêu ra từ nay được để trống. */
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

    /** Đánh dấu đang xóa. Đỉnh, cạnh của loại này được dọn ở nền, xong mới tới lượt {@link #dropLabel}. */
    private void startRemoving(Label label) {
        labels.put(label.with(label.properties(), label.propertyIndexes(), label.style(), Status.DELETING));
        events.add(new LabelRemoved(graph, label));
    }

    /** Bỏ hẳn một loại đã dọn xong. */
    public void dropLabel(Label label) {
        labels.dropDeleted(label);
    }

    /** Đổi những thuộc tính {@code forms} nhắc tới thành thuộc tính của một loại, lấy kiểu từ lời khai báo. */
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

    // ---- Chỉ mục ----

    /** Đúng một trong hai tên loại có giá trị, tên kia là null. */
    public void addIndex(String vertexLabel, String edgeLabel, IndexForm form) {
        Label label = vertexLabel != null ? schema().vertexLabel(vertexLabel) : schema().edgeLabel(edgeLabel);
        addIndex(label, form);
    }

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

    private void checkIndexNameIsFree(String name) {
        labels.indexes().filter(index -> index.name().equals(name)).findFirst().ifPresent(existing -> {
            if (DraftLabels.isAlive(existing)) {
                throw conflict("Đã có chỉ mục '%s'", name);
            }
            throw conflict("Chỉ mục cũ tên '%s' đang được dọn, hãy thử lại sau", name);
        });
    }

    /** Chỉ mục sắp thêm mà thừa thì báo lỗi; còn nếu nó làm thay được chỉ mục cũ thì bỏ chỉ mục cũ. */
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

    public void rebuildIndex(String name) {
        Label label = labels.owningIndex(name);
        rebuildIndexes(
                label,
                label.propertyIndexes().stream()
                        .filter(index -> index.name().equals(name))
                        .toList());
    }

    private void rebuildIndexes(Label label, List<Index> indexes) {
        for (Index index : indexes) {
            check(index.status() != Status.CREATING, "Chỉ mục '%s' đang được dựng rồi", index.name());
            labels.setIndexStatus(index.id(), Status.CREATING);
            events.add(new IndexAdded(graph, label, index, true));
        }
    }

    /** Ghi nhận việc dựng chỉ mục đã xong hoặc đã hỏng. Chỉ mục bị xóa trong lúc dựng thì bỏ qua. */
    public void finishIndexBuild(long id, boolean success) {
        boolean stillBuilding =
                labels.indexes().anyMatch(index -> index.id() == id && index.status() == Status.CREATING);
        if (stillBuilding) {
            labels.setIndexStatus(id, success ? Status.CREATED : Status.INVALID);
        }
    }

    public void removeIndex(String name) {
        removeIndex(labels.owningIndex(name), name);
    }

    /** Đánh dấu đang xóa. Các dòng của chỉ mục được dọn ở nền, xong mới tới lượt {@link #dropIndex}. */
    private void removeIndex(Label label, String name) {
        Index index = label.propertyIndexes().stream()
                .filter(candidate -> candidate.name().equals(name) && DraftLabels.isAlive(candidate))
                .findFirst()
                .orElseThrow(() -> bad("Loại '%s' không có chỉ mục '%s'", label.name(), name));
        labels.setIndexStatus(index.id(), Status.DELETING);
        events.add(new IndexRemoved(graph, label, index));
    }

    /** Bỏ hẳn một chỉ mục đã dọn xong. */
    public void dropIndex(long id) {
        labels.dropIndex(id);
    }

    public boolean hasIndex(String name) {
        return labels.indexes().anyMatch(index -> index.name().equals(name) && DraftLabels.isAlive(index));
    }

    // ---- Tra cứu trong bản nháp ----

    private static long nextId(long last, LongStream used) {
        long id = last + 1;
        if (used.anyMatch(other -> other == id)) {
            throw conflict("Số hiệu %d đã có chủ", id);
        }
        return id;
    }

    private static void checkNameIsFree(Label existing) {
        if (existing == null) {
            return;
        }
        if (DraftLabels.isAlive(existing)) {
            throw conflict("Đã có loại '%s'", existing.name());
        }
        throw conflict("Loại cũ tên '%s' đang được dọn, hãy thử lại sau", existing.name());
    }
}

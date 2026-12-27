package vn.graphplatform.schema.model;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.shared.text.Names;

/** Toàn bộ khai báo của một đồ thị tại một phiên bản. Không đổi được, nên nhiều luồng dùng chung an toàn. */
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

    private static <T> Map<String, T> of(Map<Long, Map<String, T>> all, Label label) {
        return all.computeIfAbsent(label.id(), id -> new HashMap<>());
    }

    /** Giá trị mà đỉnh hoặc cạnh loại này được coi là có khi thiếu thuộc tính: tên thuộc tính → giá trị đúng kiểu. */
    public Map<String, Object> defaults(Label label) {
        return (label instanceof EdgeLabel ? edgeDefaults : vertexDefaults).getOrDefault(label.id(), Map.of());
    }

    /**
     * Những thuộc tính của loại này mà ghi thêm lần nữa thì phải gộp với giá trị đang có: tên thuộc tính → cách gộp.
     */
    public Map<String, AggregateType> aggregates(Label label) {
        return (label instanceof EdgeLabel ? edgeAggregates : vertexAggregates).getOrDefault(label.id(), Map.of());
    }

    /** Những thuộc tính của loại này mà người đang xem không được biết. Chỉ khác rỗng ở bản do {@link #only} tạo ra. */
    public Set<String> hidden(Label label) {
        return (label instanceof EdgeLabel ? hiddenOfEdges : hiddenOfVertices).getOrDefault(label.id(), Set.of());
    }

    public long version() {
        return version;
    }

    /** Số hiệu của loại cha, hoặc của chính loại này nếu nó không có cha. */
    public long parentOf(Label label) {
        return label instanceof EdgeLabel edge && edge.parentLabel() != null
                ? edgeLabel(edge.parentLabel()).id()
                : label.id();
    }

    public List<PropertyKey> properties() {
        return List.copyOf(properties.values());
    }

    /** Mọi loại đỉnh, trừ loại đang bị xóa. */
    public List<VertexLabel> vertexLabels() {
        return vertexLabels.values().stream()
                .filter(label -> label.status() != Status.DELETING)
                .toList();
    }

    /** Mọi loại cạnh, trừ loại đang bị xóa. */
    public List<EdgeLabel> edgeLabels() {
        return edgeLabels.values().stream()
                .filter(label -> label.status() != Status.DELETING)
                .toList();
    }

    /** Những thuộc tính không thuộc loại đỉnh nào mà do chương trình tính toán ghi vào. */
    public List<PropertyKey> olap() {
        return olap;
    }

    public PropertyKey property(String name) {
        PropertyKey key = properties.get(name);
        if (key == null) {
            throw missing("Chưa khai báo thuộc tính '%s'%s", name, Names.hint(name, properties.keySet()));
        }
        return key;
    }

    public VertexLabel vertexLabel(String name) {
        return alive(vertexLabels.get(name), "đỉnh", name, this::vertexLabels);
    }

    public EdgeLabel edgeLabel(String name) {
        return alive(edgeLabels.get(name), "cạnh", name, this::edgeLabels);
    }

    /** Các loại con của một loại cha; loại thường thì trả về chính nó. */
    public List<EdgeLabel> family(EdgeLabel label) {
        if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
            return List.of(label);
        }
        return edgeLabels().stream()
                .filter(child -> label.name().equals(child.parentLabel()))
                .toList();
    }

    /** Tìm theo số hiệu, kể cả loại đang bị xóa. Trả về null nếu không còn. */
    public PropertyKey property(long id) {
        return propertyById.get(id);
    }

    public VertexLabel vertexLabel(long id) {
        return vertexLabelById.get(id);
    }

    public EdgeLabel edgeLabel(long id) {
        return edgeLabelById.get(id);
    }

    /** Mọi loại đỉnh và loại cạnh, kể cả loại đang bị xóa. */
    public List<Label> everyLabel() {
        return Stream.<Label>concat(vertexLabels.values().stream(), edgeLabels.values().stream())
                .toList();
    }

    /**
     * Phần schema mà người có quyền này được biết. Loại cạnh chỉ hiện khi loại đỉnh ở cả hai đầu cũng hiện; thuộc tính
     * chỉ hiện khi có loại nào đang hiện dùng tới nó. Thuộc tính tạo nên ID thì không giấu được, vì nhìn ID là biết.
     */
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

    /**
     * Loại này sau khi bỏ những thuộc tính bị giấu, và bỏ cả những chỉ mục dùng tới chúng, vì tìm theo chỉ mục cũng là
     * một cách dò ra giá trị.
     */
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

    public Collection<VertexLabel> everyVertexLabel() {
        return vertexLabels.values();
    }

    public Collection<EdgeLabel> everyEdgeLabel() {
        return edgeLabels.values();
    }

    /** @param others chỉ được hỏi tới khi báo lỗi, vì hàm này chạy cho từng cạnh đọc được */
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
}

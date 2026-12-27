package vn.graphplatform.algorithm.olap.embedding;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Cả đồ thị trong bộ nhớ, còn giữ loại và thuộc tính của từng đỉnh, từng cạnh. Đỉnh cùng loại được đánh số liền nhau.
 *
 * <p>Có những đỉnh chỉ là đồ của một đỉnh khác: số điện thoại, tài khoản, chuyến đi của một người. Cuộc gọi nối hai số
 * điện thoại, nhưng điều đáng biết là hai người gọi cho nhau. Vì vậy mỗi đỉnh như thế có một chủ ({@link #owner}), và
 * mọi việc của nó được kể cho cả chủ.
 */
final class TypedGraph {
    /** Ước lượng bộ nhớ cho mỗi đỉnh, mỗi cạnh, gồm cả phần để tính. */
    private static final long PER_VERTEX = 1500;

    private static final long PER_EDGE = 100;
    /** Mỗi cạnh có thể thành tám ô trong danh sách hàng xóm, và cả danh sách phải nằm vừa một mảng. */
    private static final int MOST = 250_000_000;
    /**
     * Một chủ có trung bình nhiều đồ hơn thế này thì không phải là chủ, mà là nơi chốn hay nhóm: cả trăm người ở một
     * tỉnh.
     */
    private static final int FEW = 10;

    /** @param first số thứ tự của đỉnh đầu tiên thuộc loại này */
    record Kind(String name, int first, int size, List<NumberColumn> numbers, List<CategoryColumn> choices) {}

    /**
     * Một đầu của một loại cạnh.
     *
     * @param vertices đỉnh ở đầu này của từng cạnh
     * @param distinct trong đó có bao nhiêu đỉnh khác nhau
     */
    record End(Kind kind, int[] vertices, int distinct) {
        End(Kind kind, int[] vertices) {
            this(
                    kind,
                    vertices,
                    Arrays.stream(vertices)
                            .collect(BitSet::new, BitSet::set, BitSet::or)
                            .cardinality());
        }
    }

    record Relation(String name, End source, End target, List<NumberColumn> numbers) {
        List<End> ends() {
            return List.of(source, target);
        }

        int size() {
            return source.vertices.length;
        }
    }

    final Object[] ids;
    /** Chủ của từng đỉnh, -1 là không có. */
    final int[] owner;

    final List<Kind> kinds = new ArrayList<>();
    final List<Relation> relations = new ArrayList<>();
    final List<EmbeddingLayout.Ownership> ownerships = new ArrayList<>();
    private final long total;
    private long done;

    private TypedGraph(int vertices, long edges) {
        this.ids = new Object[vertices];
        this.owner = new int[vertices];
        this.total = vertices + edges;
        Arrays.fill(owner, -1);
    }

    static TypedGraph load(AlgorithmRun algorithmRun) {
        return algorithmRun.read(view -> {
            check(view.whole(), "Vector phải tính trên cả đồ thị, nên chỉ người xem được cả đồ thị mới chạy được");
            long vertices = view.countVertices(List.of());
            long edges = view.countEdges(List.of());
            check(vertices <= MOST && edges <= MOST, "Đồ thị quá lớn: tối đa %d đỉnh và %d cạnh", MOST, MOST);
            algorithmRun.reserve(vertices * PER_VERTEX + edges * PER_EDGE);
            TypedGraph graph = new TypedGraph((int) vertices, edges);
            Map<Object, Integer> numbers = HashMap.newHashMap((int) vertices);
            for (VertexLabel label : view.schema().vertexLabels()) {
                graph.vertices(algorithmRun, view, label, numbers);
            }
            for (EdgeLabel label : view.schema().edgeLabels()) {
                if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                    graph.edges(algorithmRun, view, label, numbers);
                }
            }
            graph.findOwners();
            return graph;
        });
    }

    private void vertices(
            AlgorithmRun algorithmRun, LimitedGraphSession view, VertexLabel label, Map<Object, Integer> numbers) {
        int first = numbers.size();
        int size = (int) view.countVertices(List.of(label.name()));
        // Mã và tên là để phân biệt, không phải để so xem có giống nhau không.
        List<Property> traits = label.properties().stream()
                .filter(property -> !label.keys().contains(property.name())
                        && !label.displayFields().contains(property.name()))
                .toList();
        List<NumberColumn> columns = columns(traits, size);
        List<CategoryColumn> choices = traits.stream()
                .filter(CategoryColumn::fits)
                .map(property -> new CategoryColumn(property.name(), size))
                .toList();
        forEach(view.vertices(Search.label(label.name())), (Vertex vertex) -> {
            int number = numbers.size();
            ids[number] = vertex.id();
            numbers.put(vertex.id(), number);
            columns.forEach(numberColumn ->
                    numberColumn.set(number - first, vertex.properties().get(numberColumn.property())));
            choices.forEach(categoryColumn ->
                    categoryColumn.set(number - first, vertex.properties().get(categoryColumn.property)));
            loaded(algorithmRun);
        });
        kinds.add(new Kind(
                label.name(),
                first,
                numbers.size() - first,
                columns,
                choices.stream().filter(CategoryColumn::useful).toList()));
    }

    private void edges(
            AlgorithmRun algorithmRun, LimitedGraphSession view, EdgeLabel label, Map<Object, Integer> numbers) {
        int size = (int) view.countEdges(List.of(label.name()));
        int[] from = new int[size];
        int[] to = new int[size];
        List<NumberColumn> columns = columns(label.properties(), size);
        int[] count = {0};
        forEach(view.edges(Search.label(label.name())), (Edge edge) -> {
            Integer source = numbers.get(edge.source());
            Integer target = numbers.get(edge.target());
            if (source == null || target == null) {
                return;
            }
            int number = count[0]++;
            from[number] = source;
            to[number] = target;
            columns.forEach(
                    numberColumn -> numberColumn.set(number, edge.properties().get(numberColumn.property())));
            loaded(algorithmRun);
        });
        // Đỉnh, cạnh hết hạn giữa lúc đếm và lúc đọc thì đọc được ít hơn đã đếm.
        if (count[0] == 0) {
            return;
        }
        relations.add(new Relation(
                label.name(),
                new End(kind(from[0]), Arrays.copyOf(from, count[0])),
                new End(kind(to[0]), Arrays.copyOf(to, count[0])),
                columns));
    }

    private static List<NumberColumn> columns(List<Property> properties, int size) {
        return properties.stream()
                .filter(NumberColumn::fits)
                .map(property -> NumberColumn.of(property, size))
                .toList();
    }

    private static <T> void forEach(Stream<T> all, Consumer<T> work) {
        try (all) {
            all.forEach(work);
        }
    }

    private void loaded(AlgorithmRun algorithmRun) {
        if (++done % 1024 == 0) {
            algorithmRun.loaded(done, total);
        }
    }

    private Kind kind(int vertex) {
        return kinds.stream()
                .filter(kind -> vertex >= kind.first && vertex < kind.first + kind.size)
                .findFirst()
                .orElseThrow();
    }

    // ---- Tìm chủ ----

    /** Một loại cạnh mà theo đó mỗi đỉnh ở đầu {@code owned} chỉ nối với một đỉnh ở đầu {@code owner}. */
    private record Belonging(Relation relation, End owned, End owner) {
        /** Mỗi chủ có trung bình bao nhiêu đỉnh như vậy. */
        double share() {
            return (double) relation.size() / owner.distinct;
        }
    }

    private void findOwners() {
        List<Belonging> all = relations.stream()
                .filter(relation -> relation.source.kind != relation.target.kind)
                .flatMap(relation -> Stream.of(
                        new Belonging(relation, relation.source, relation.target),
                        new Belonging(relation, relation.target, relation.source)))
                .filter(belonging -> belonging.owned.distinct == belonging.relation.size())
                .toList();
        // Nối một với một thì đầu nào cũng có thể là chủ. Loại có nhiều thứ đi kèm hơn, rồi tới loại đông hơn, là nhân
        // vật chính.
        Comparator<Kind> leading = Comparator.<Kind>comparingLong(kind -> all.stream()
                        .filter(belonging -> belonging.owner.kind == kind)
                        .count())
                .thenComparingInt(Kind::size)
                .thenComparing(Kind::first, Comparator.reverseOrder());
        for (Kind kind : kinds) {
            // Đã có đồ của riêng mình thì là một nhân vật trong đồ thị, không phải là đồ của ai.
            if (all.stream().anyMatch(belonging -> belonging.owner.kind == kind && belonging.share() > 1)) {
                continue;
            }
            all.stream()
                    .filter(belonging -> belonging.owned.kind == kind && belonging.share() <= FEW)
                    .filter(belonging -> belonging.share() > 1 || leading.compare(belonging.owner.kind, kind) > 0)
                    .min(Comparator.comparingDouble(Belonging::share))
                    .ifPresent(this::own);
        }
    }

    private void own(Belonging belonging) {
        for (int i = 0; i < belonging.relation.size(); i++) {
            owner[belonging.owned.vertices[i]] = belonging.owner.vertices[i];
        }
        ownerships.add(new EmbeddingLayout.Ownership(
                belonging.owned.kind.name, belonging.relation.name, belonging.owner.kind.name));
    }

    /** Đồ của đỉnh loại {@code owner} có gồm đỉnh loại {@code kind} không. */
    boolean owns(Kind owner, Kind kind) {
        return ownerships.stream()
                .anyMatch(known ->
                        known.label().equals(kind.name) && known.owner().equals(owner.name));
    }

    /** Số đỉnh thật sự đọc được. */
    int size() {
        return kinds.isEmpty() ? 0 : kinds.getLast().first + kinds.getLast().size;
    }
}

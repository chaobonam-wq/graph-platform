package vn.graphplatform.algorithm.similar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import vn.graphplatform.algorithm.olap.embedding.EmbeddingLayout;
import vn.graphplatform.algorithm.similar.SimilarResult.Amount;
import vn.graphplatform.algorithm.similar.SimilarResult.Deed;
import vn.graphplatform.algorithm.similar.SimilarResult.Way;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;

/**
 * Một đỉnh cùng đồ của nó làm gì và với ai, đọc thẳng từ đồ thị. Vector cho biết hai đỉnh giống nhau, còn đây là để nói
 * được vì sao.
 */
public final class VertexProfile {
    /** Đọc nhiều nhất chừng này cạnh của một đỉnh. */
    private static final int MOST = 2000;
    /** Hơn kém nhau trong khoảng này thì coi như ngang nhau. */
    private static final double CLOSE = 0.6;

    private static final class Tally {
        private long count;
        private final Map<String, DoubleSummaryStatistics> amounts = new TreeMap<>();
    }

    private final LimitedGraphSession view;
    private final EmbeddingLayout embeddingLayout;
    private final Object id;
    /** Những đỉnh nó có quan hệ, và nối với chúng mấy lần. */
    private final Map<Object, Integer> near = new LinkedHashMap<>();

    private final Map<Object, Set<Way>> ways = new LinkedHashMap<>();
    private final Map<Way, Tally> deeds = new LinkedHashMap<>();
    private int read;

    public VertexProfile(LimitedGraphSession view, EmbeddingLayout embeddingLayout, Vertex vertex) {
        this.view = view;
        this.embeddingLayout = embeddingLayout;
        this.id = vertex.id();
        read(id, null);
        for (EmbeddingLayout.Ownership ownership : embeddingLayout.ownerships()) {
            if (!ownership.owner().equals(vertex.label())) {
                continue;
            }
            others(id, ownership.relation(), MOST).forEach(thing -> read(thing, ownership.relation()));
        }
    }

    /** @param except bỏ qua loại cạnh này, vì nó chỉ nối về chủ */
    private void read(Object from, String except) {
        try (Stream<Edge> edges = view.edges(from, Direction.BOTH, List.of())) {
            for (Edge edge : (Iterable<Edge>) edges.limit(MOST - read)::iterator) {
                read++;
                if (!edge.label().equals(except)) {
                    note(from, edge);
                }
            }
        }
    }

    private void note(Object from, Edge edge) {
        boolean outgoing = edge.source().equals(from);
        EdgeLabel label = view.schema().edgeLabel(edge.label());
        Way way = new Way(edge.label(), outgoing);
        Tally tally = deeds.computeIfAbsent(way, _ -> new Tally());
        tally.count++;
        edge.properties().forEach((name, value) -> {
            if (value instanceof Number number) {
                tally.amounts
                        .computeIfAbsent(name, _ -> new DoubleSummaryStatistics())
                        .accept(number.doubleValue());
            }
        });
        Object other = outgoing ? edge.target() : edge.source();
        Object owner = owner(other, outgoing ? label.targetLabel() : label.sourceLabel());
        if (owner.equals(id)) {
            return;
        }
        near.merge(owner, 1, Integer::sum);
        ways.computeIfAbsent(owner, _ -> new HashSet<>()).add(way);
    }

    private Object owner(Object vertex, String label) {
        return embeddingLayout.ownerships().stream()
                .filter(ownership -> ownership.label().equals(label))
                .flatMap(ownership -> others(vertex, ownership.relation(), 1).stream())
                .findFirst()
                .orElse(vertex);
    }

    private List<Object> others(Object from, String relation, int most) {
        try (Stream<Edge> edges = view.edges(from, Direction.BOTH, List.of(relation))) {
            return edges.limit(most)
                    .map(edge -> edge.source().equals(from) ? edge.target() : edge.source())
                    .toList();
        }
    }

    public List<Way> direct(VertexProfile other) {
        return ways.getOrDefault(other.id, Set.of()).stream()
                .sorted(Comparator.comparing(Way::relation).thenComparing(Way::outgoing))
                .toList();
    }

    /** Những đỉnh cả hai cùng có quan hệ, nối nhiều lần đứng trước. */
    public List<Object> shared(VertexProfile other) {
        return near.keySet().stream()
                .filter(vertex -> other.near.containsKey(vertex) && !vertex.equals(other.id))
                .sorted(Comparator.comparingInt(vertex -> -Math.min(near.get(vertex), other.near.get(vertex))))
                .toList();
    }

    /** Những việc cả hai làm từ hai lần trở lên và nhiều ngang nhau, việc làm nhiều đứng trước. */
    public List<Deed> alike(VertexProfile other) {
        List<Deed> alike = new ArrayList<>();
        deeds.forEach((way, mine) -> {
            Tally theirs = other.deeds.get(way);
            if (theirs == null || Math.min(mine.count, theirs.count) < 2 || !close(mine.count, theirs.count)) {
                return;
            }
            List<Amount> amounts = new ArrayList<>();
            mine.amounts.forEach((name, values) -> {
                DoubleSummaryStatistics others = theirs.amounts.get(name);
                if (others != null && !(year(values) && year(others))) {
                    amounts.add(new Amount(name, mean(values), mean(others)));
                }
            });
            alike.add(new Deed(way, mine.count, theirs.count, amounts));
        });
        // Mỗi chuyến đi có một nơi đi, một nơi đến: cùng một việc, nói một lần là đủ.
        Set<List<Long>> told = new HashSet<>();
        return alike.stream()
                .sorted(Comparator.comparingLong((Deed deed) -> -Math.min(deed.count(), deed.other()))
                        .thenComparing(deed -> deed.amounts().isEmpty()))
                .filter(deed -> told.add(List.of(deed.count(), deed.other()))
                        || !deed.amounts().isEmpty())
                .toList();
    }

    private static double mean(DoubleSummaryStatistics values) {
        return Math.rint(values.getAverage() * 100) / 100;
    }

    private static boolean close(double one, double other) {
        return Math.min(one, other) >= CLOSE * Math.max(one, other);
    }

    /** Năm học, năm quen nhau: tính trung bình không để làm gì. */
    private static boolean year(DoubleSummaryStatistics values) {
        return values.getMin() >= 1900 && values.getMax() <= 2100;
    }
}

package vn.graphplatform.query.gremlin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import org.apache.tinkerpop.gremlin.process.traversal.Compare;
import org.apache.tinkerpop.gremlin.process.traversal.Contains;
import org.apache.tinkerpop.gremlin.process.traversal.P;
import org.apache.tinkerpop.gremlin.process.traversal.step.HasContainerHolder;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.GraphStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.util.HasContainer;
import org.apache.tinkerpop.gremlin.process.traversal.util.AndP;
import org.apache.tinkerpop.gremlin.structure.Element;
import org.apache.tinkerpop.gremlin.structure.util.StringFactory;
import org.apache.tinkerpop.gremlin.util.iterator.IteratorUtils;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;

/** Bước V() hoặc E() đã gộp các điều kiện has() đứng sau, để tìm bằng chỉ mục. */
final class SearchStep<S, E extends Element> extends GraphStep<S, E> implements HasContainerHolder<S, E> {
    private final List<HasContainer> conditions = new ArrayList<>();

    SearchStep(GraphStep<S, E> step) {
        super(step.getTraversal(), step.getReturnClass(), step.isStartStep(), step.getIds());
        step.getLabels().forEach(this::addLabel);
        setIteratorSupplier(this::find);
    }

    @SuppressWarnings("unchecked")
    private Iterator<E> find() {
        GremlinGraph graph = (GremlinGraph) getTraversal().getGraph().orElseThrow();
        // Điều kiện đưa xuống miền element có thể nới hơn điều kiện gốc nên luôn kiểm lại.
        Predicate<Element> matches = element -> HasContainer.testAll(element, conditions);
        if (ids == null) {
            return Collections.emptyIterator();
        }
        if (ids.length > 0) {
            return IteratorUtils.filter(
                    (Iterator<E>) (returnsVertex() ? graph.vertices(ids) : graph.edges(ids)), matches::test);
        }
        Search search = search(graph.data.schema());
        return (Iterator<E>)
                (returnsVertex() ? graph.searchVertices(search, matches) : graph.searchEdges(search, matches));
    }

    private Search search(Schema schema) {
        List<Condition> usable = conditions.stream()
                .filter(SearchStrategy::isProperty)
                .map(has -> condition(schema.property(has.getKey()), has.getPredicate()))
                .flatMap(Optional::stream)
                .toList();
        return new Search(labels(), usable);
    }

    List<String> labels() {
        return conditions.stream()
                .filter(SearchStrategy::isLabel)
                .map(SearchStrategy::labels)
                .filter(names -> !names.isEmpty())
                .findFirst()
                .orElse(List.of());
    }

    /** Không hỏi gì ngoài một danh sách loại. */
    boolean onlyLabels() {
        return ids != null
                && ids.length == 0
                && (conditions.isEmpty()
                        || conditions.size() == 1
                                && SearchStrategy.isLabel(conditions.getFirst())
                                && !labels().isEmpty());
    }

    private static Optional<Condition> condition(PropertyKey key, P<?> predicate) {
        Object comparison = predicate.getBiPredicate();
        Operator operator = switch (comparison) {
            case Compare.eq -> key.cardinality() == PropertyKey.Cardinality.SINGLE ? Operator.EQ : Operator.CONTAINS;
            case Compare.gt -> Operator.GT;
            case Compare.gte -> Operator.GTE;
            case Compare.lt -> Operator.LT;
            case Compare.lte -> Operator.LTE;
            case Contains.within -> Operator.IN;
            default -> null;
        };
        return operator == null
                ? Optional.empty()
                : LimitedGraphSession.condition(key, operator, GremlinGraph.stored(predicate.getValue()));
    }

    @Override
    public List<HasContainer> getHasContainers() {
        return Collections.unmodifiableList(conditions);
    }

    @Override
    public void addHasContainer(HasContainer condition) {
        // between(1, 5) là hai điều kiện, tách ra thì mỗi cái đều tìm được bằng chỉ mục.
        if (condition.getPredicate() instanceof AndP<?> all) {
            all.getPredicates().forEach(part -> addHasContainer(new HasContainer(condition.getKey(), part)));
        } else {
            conditions.add(condition);
        }
    }

    @Override
    public int hashCode() {
        return super.hashCode() ^ conditions.hashCode();
    }

    @Override
    public boolean equals(Object other) {
        return super.equals(other);
    }

    @Override
    public String toString() {
        return StringFactory.stepString(
                this,
                returnClass.getSimpleName().toLowerCase(Locale.ROOT),
                ids == null ? List.of() : List.of(ids),
                conditions);
    }
}

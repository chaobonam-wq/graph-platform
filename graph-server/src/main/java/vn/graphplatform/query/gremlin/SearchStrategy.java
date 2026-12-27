package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.apache.tinkerpop.gremlin.process.computer.traversal.step.VertexComputing;
import org.apache.tinkerpop.gremlin.process.traversal.Compare;
import org.apache.tinkerpop.gremlin.process.traversal.Contains;
import org.apache.tinkerpop.gremlin.process.traversal.P;
import org.apache.tinkerpop.gremlin.process.traversal.Step;
import org.apache.tinkerpop.gremlin.process.traversal.Traversal;
import org.apache.tinkerpop.gremlin.process.traversal.TraversalStrategy.ProviderOptimizationStrategy;
import org.apache.tinkerpop.gremlin.process.traversal.step.HasContainerHolder;
import org.apache.tinkerpop.gremlin.process.traversal.step.Mutating;
import org.apache.tinkerpop.gremlin.process.traversal.step.ReadWriting;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.HasStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.CountGlobalStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.ElementMapStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.GraphStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.NoOpBarrierStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.PropertiesStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.PropertyMapStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.sideEffect.SubgraphStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.util.HasContainer;
import org.apache.tinkerpop.gremlin.process.traversal.strategy.AbstractTraversalStrategy;
import org.apache.tinkerpop.gremlin.process.traversal.util.ConnectiveP;
import org.apache.tinkerpop.gremlin.process.traversal.util.TraversalHelper;
import org.apache.tinkerpop.gremlin.structure.Graph;
import org.apache.tinkerpop.gremlin.structure.T;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.shared.text.Names;

/**
 * Sửa câu trước khi TinkerPop chạy: chặn bước không được phép, kiểm tra tên loại và tên thuộc tính, và gộp các bước
 * has() vào bước tìm đứng ngay trước để tìm được bằng chỉ mục thay vì đọc hết đồ thị.
 */
final class SearchStrategy extends AbstractTraversalStrategy<ProviderOptimizationStrategy>
        implements ProviderOptimizationStrategy {
    static final SearchStrategy INSTANCE = new SearchStrategy();

    private SearchStrategy() {}

    @Override
    public void apply(Traversal.Admin<?, ?> traversal) {
        // Những thứ như by('name') cũng là một traversal, nhưng không có bước nào và không gắn với đồ thị.
        if (traversal.getSteps().isEmpty()) {
            return;
        }
        LimitedGraphSession data = ((GremlinGraph)
                        TraversalHelper.getRootTraversal(traversal).getGraph().orElseThrow())
                .data;
        for (Step<?, ?> step : List.copyOf(traversal.getSteps())) {
            inspect(step, data);
        }
        for (GraphStep<?, ?> step : TraversalHelper.getStepsOfClass(GraphStep.class, traversal)) {
            fold(step, traversal);
        }
        if (traversal.isRoot()) {
            countByLabel(traversal);
        }
    }

    private static void inspect(Step<?, ?> step, LimitedGraphSession data) {
        Schema schema = data.schema();
        switch (step) {
            case ReadWriting _ -> throw bad("Không dùng được io() vì nó đọc ghi file trên máy chủ");
            case VertexComputing _ ->
                throw bad("Câu Gremlin ở đây không chạy được các bước tính trên cả "
                        + "đồ thị như pageRank(), shortestPath()");
            case SubgraphStep _ ->
                throw bad("Không dùng được subgraph(). Muốn lấy một phần đồ thị thì trả về cạnh, ví dụ g.V(1).bothE()");
            // Phải biết câu có ghi ngay từ đầu. Đợi tới lúc chạy thì phần ghi có thể nằm sau chỗ đã lấy đủ kết quả.
            case Mutating<?> _ -> data.editor();
            case HasContainerHolder<?, ?> holder ->
                List.copyOf(holder.getHasContainers()).forEach(has -> prepare(holder, has, schema));
            case PropertiesStep<?> properties -> checkKnown(schema, properties.getPropertyKeys());
            case PropertyMapStep<?, ?> properties -> checkKnown(schema, properties.getPropertyKeys());
            case ElementMapStep<?, ?> properties -> checkKnown(schema, properties.getPropertyKeys());
            default -> {}
        }
    }

    /** Tên null thì TinkerPop coi như một thuộc tính không ai có. */
    private static void checkKnown(Schema schema, String[] keys) {
        Stream.of(keys)
                .filter(key -> key != null && !AlgorithmResults.isResult(key))
                .forEach(schema::property);
    }

    private static void prepare(HasContainerHolder<?, ?> holder, HasContainer has, Schema schema) {
        if (isLabel(has)) {
            List<String> names = labels(has);
            List<String> real = names.stream()
                    .flatMap(name -> family(name, schema))
                    .distinct()
                    .toList();
            if (real.equals(names)) {
                return;
            }
            holder.removeHasContainer(has);
            holder.addHasContainer(new HasContainer(has.getKey(), P.within(real)));
        } else if (isProperty(has)) {
            fit(has.getPredicate(), schema.property(has.getKey()));
        }
    }

    static boolean isLabel(HasContainer has) {
        return T.label.getAccessor().equals(has.getKey());
    }

    /** Điều kiện về một thuộc tính có khai báo, nên có thể tìm bằng chỉ mục. */
    static boolean isProperty(HasContainer has) {
        return has.getKey() != null && !Graph.Hidden.isHidden(has.getKey()) && !AlgorithmResults.isResult(has.getKey());
    }

    /** Tên các loại mà điều kiện này chấp nhận, hoặc rỗng nếu nó không liệt kê ra. */
    static List<String> labels(HasContainer has) {
        if (has.getBiPredicate() == Compare.eq && has.getValue() instanceof String name) {
            return List.of(name);
        }
        if (has.getBiPredicate() == Contains.within && has.getValue() instanceof Collection<?> names) {
            return names.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .toList();
        }
        return List.of();
    }

    /** Cạnh chỉ mang tên loại con, nên hỏi loại cha phải đổi ra tên các loại con. */
    static Stream<String> family(String name, Schema schema) {
        if (schema.vertexLabels().stream().anyMatch(label -> label.name().equals(name))) {
            return Stream.of(name);
        }
        List<String> names = Stream.concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
                .map(Label::name)
                .toList();
        check(names.contains(name), "Chưa khai báo loại đỉnh hay loại cạnh '%s'%s", name, Names.hint(name, names));
        return schema.family(schema.edgeLabel(name)).stream().map(EdgeLabel::name);
    }

    /** Đổi giá trị cần so về đúng kiểu của thuộc tính, ví dụ ngày viết dưới dạng chữ. */
    @SuppressWarnings("unchecked")
    private static void fit(P<?> predicate, PropertyKey key) {
        if (predicate instanceof ConnectiveP<?> group) {
            group.getPredicates().forEach(part -> fit(part, key));
        } else if (predicate.getBiPredicate() instanceof Compare || predicate.getBiPredicate() instanceof Contains) {
            Object value = predicate.getValue();
            ((P<Object>) predicate)
                    .setValue(
                            value instanceof Collection<?> items
                                    ? items.stream().map(item -> fit(item, key)).toList()
                                    : fit(value, key));
        }
    }

    private static Object fit(Object value, PropertyKey key) {
        if (value == null) {
            return null;
        }
        return switch (key.dataType()) {
            case DATE, UUID -> GremlinGraph.shown(Values.parse(key.name(), key.dataType(), GremlinGraph.stored(value)));
            // 1.1 kiểu double không bằng 1.1 kiểu float.
            case FLOAT -> value instanceof Number number ? (Object) number.floatValue() : value;
            default -> value;
        };
    }

    private static <S, E extends org.apache.tinkerpop.gremlin.structure.Element> void fold(
            GraphStep<S, E> step, Traversal.Admin<?, ?> traversal) {
        SearchStep<S, E> search = new SearchStep<>(step);
        TraversalHelper.replaceStep(step, search, traversal);
        for (Step<?, ?> next = search.getNextStep();
                next instanceof HasStep || next instanceof NoOpBarrierStep;
                next = next.getNextStep()) {
            if (!(next instanceof HasStep<?> has)) {
                continue;
            }
            has.getHasContainers().stream()
                    .filter(condition -> !GraphStep.processHasContainerIds(search, condition))
                    .forEach(search::addHasContainer);
            TraversalHelper.copyLabels(next, next.getPreviousStep(), false);
            traversal.removeStep(next);
        }
    }

    /** {@code g.V().count()} và {@code g.V().hasLabel('x').count()} chỉ cần đếm khóa, không phải đọc từng đỉnh. */
    private static void countByLabel(Traversal.Admin<?, ?> traversal) {
        if (traversal.getSteps().size() < 2
                || !(traversal.getStartStep() instanceof SearchStep<?, ?> search)
                || !(search.getNextStep() instanceof CountGlobalStep<?> count)
                || !search.onlyLabels()) {
            return;
        }
        LabelCountStep all = new LabelCountStep(traversal, search.returnsVertex(), search.labels());
        TraversalHelper.copyLabels(count, all, false);
        traversal.removeStep(count);
        traversal.removeStep(search);
        traversal.addStep(0, all);
    }
}

package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.tinkerpop.gremlin.process.traversal.Step;
import org.apache.tinkerpop.gremlin.process.traversal.Traversal;
import org.apache.tinkerpop.gremlin.process.traversal.lambda.ValueTraversal;
import org.apache.tinkerpop.gremlin.process.traversal.step.TraversalParent;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.FilterStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.HasStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.OrStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.RangeGlobalStepContract;
import org.apache.tinkerpop.gremlin.process.traversal.step.filter.TailGlobalStepContract;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.EdgeOtherVertexStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.EdgeVertexStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.ElementMapStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.GraphStepContract;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.GroupStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.NoOpBarrierStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.OrderGlobalStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.ProjectStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.PropertiesStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.PropertyMapStep;
import org.apache.tinkerpop.gremlin.process.traversal.step.map.VertexStepContract;
import org.apache.tinkerpop.gremlin.process.traversal.step.util.HasContainer;
import org.apache.tinkerpop.gremlin.structure.Direction;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Đi dọc câu Gremlin do AI viết để tìm chỗ chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hỏi thuộc tính mà
 * loại đó không có, dùng bước của đỉnh khi đang đứng ở cạnh. Người viết thì để yên; AI viết thì phải báo để viết lại,
 * nếu không người hỏi sẽ tưởng là không có dữ liệu.
 *
 * <p>Các bước được nhận ra qua giao diện chung (…Contract), vì lúc mới dựng TinkerPop dùng bước tạm thay cho bước thật.
 * Ở mỗi bước chỉ cần nhớ đang đứng ở những loại nào. Danh sách {@code null} nghĩa là không biết, khi đó không báo gì.
 */
final class GremlinSchemaCheck {
    private final Schema schema;

    private GremlinSchemaCheck(Schema schema) {
        this.schema = schema;
    }

    static void check(Schema schema, Traversal.Admin<?, ?> traversal) {
        new GremlinSchemaCheck(schema).walk(traversal, null);
    }

    private void walk(Traversal.Admin<?, ?> traversal, List<? extends Label> start) {
        // by('tên') là một traversal không có bước nào.
        if (traversal instanceof ValueTraversal<?, ?> value) {
            properties(start, value.getPropertyKey());
        }
        List<? extends Label> here = start;
        for (Step<?, ?> step : traversal.getSteps()) {
            here = after(step, here);
        }
    }

    /** Các loại có thể đứng ở đó sau một bước. */
    private List<? extends Label> after(Step<?, ?> step, List<? extends Label> here) {
        return switch (step) {
            case GraphStepContract<?, ?> all -> all.returnsVertex() ? schema.vertexLabels() : edges();
            case HasStep<?> has -> {
                List<? extends Label> left = here;
                for (HasContainer condition : has.getHasContainers()) {
                    left = keep(condition, left);
                }
                yield left;
            }
            case VertexStepContract<?> move -> move(move, here);
            case EdgeVertexStep end -> ends(end.getDirection(), here);
            case EdgeOtherVertexStep _ -> ends(Direction.BOTH, here);
            case PropertiesStep<?> read -> properties(here, read.getPropertyKeys());
            case PropertyMapStep<?, ?> read -> properties(here, read.getPropertyKeys());
            case ElementMapStep<?, ?> read -> properties(here, read.getPropertyKeys());
            // Một nhánh của or() không ra gì thì nhánh khác vẫn có thể ra.
            case OrStep<?> _, NoOpBarrierStep<?> _, RangeGlobalStepContract<?> _, TailGlobalStepContract<?> _ -> here;
            case FilterStep<?> filter -> {
                if (filter instanceof TraversalParent parent) {
                    children(parent, here);
                }
                yield here;
            }
            case OrderGlobalStep<?, ?> order -> {
                children(order, here);
                yield here;
            }
            case ProjectStep<?, ?> project -> children(project, here);
            case GroupStep<?, ?, ?> group -> children(group, here);
            default -> null;
        };
    }

    private List<? extends Label> children(TraversalParent parent, List<? extends Label> here) {
        for (Traversal.Admin<?, ?> child : parent.getLocalChildren()) {
            walk(child, here);
        }
        return null;
    }

    private List<? extends Label> keep(HasContainer condition, List<? extends Label> here) {
        if (SearchStrategy.isProperty(condition)) {
            properties(here, condition.getKey());
            return here == null
                    ? null
                    : here.stream()
                            .filter(label -> has(label, condition.getKey()))
                            .toList();
        }
        List<String> names = SearchStrategy.isLabel(condition) ? SearchStrategy.labels(condition) : List.of();
        if (names.isEmpty()) {
            return here;
        }
        List<String> real = names.stream()
                .flatMap(name -> SearchStrategy.family(name, schema))
                .toList();
        if (here == null) {
            return null;
        }
        List<? extends Label> left =
                here.stream().filter(label -> real.contains(label.name())).toList();
        if (left.isEmpty()) {
            throw bad("Chỗ hasLabel('%s') đang là %s nên không bao giờ khớp", names.getFirst(), named(here));
        }
        return left;
    }

    /**
     * Hỏi thuộc tính mà không loại nào ở đây có thì chắc chắn không ra gì. Sau bước này là giá trị, không còn là đỉnh
     * hay cạnh.
     */
    private List<? extends Label> properties(List<? extends Label> here, String... keys) {
        for (String key : keys) {
            if (key == null || AlgorithmResults.isResult(key)) {
                continue;
            }
            schema.property(key);
            if (here == null || here.isEmpty() || here.stream().anyMatch(label -> has(label, key))) {
                continue;
            }
            String owners = Stream.<Label>concat(schema.vertexLabels().stream(), edges().stream())
                    .filter(label -> has(label, key))
                    .map(label -> kind(label) + " '" + label.name() + "'")
                    .collect(Collectors.joining(", "));
            throw bad(
                    "%s không có thuộc tính '%s'%s",
                    named(here), key, owners.isEmpty() ? "" : ". Thuộc tính này nằm ở " + owners);
        }
        return null;
    }

    private List<? extends Label> move(VertexStepContract<?> step, List<? extends Label> here) {
        List<EdgeLabel> named = Stream.of(step.getEdgeLabels())
                .map(schema::edgeLabel)
                .flatMap(label -> schema.family(label).stream())
                .toList();
        List<EdgeLabel> all = named.isEmpty() ? edges() : named;
        String word = step.getDirection().name().toLowerCase(Locale.ROOT) + (step.returnsEdge() ? "E" : "");
        if (here != null && here.stream().anyMatch(EdgeLabel.class::isInstance)) {
            throw bad(
                    "%s() phải đi từ đỉnh, nhưng chỗ này đang là %s. Hãy thêm inV() hoặc outV() vào trước",
                    word, named(here));
        }
        List<EdgeLabel> possible = all.stream()
                .filter(edge -> here == null || starts(edge, step.getDirection(), here))
                .toList();
        if (possible.isEmpty() && !named.isEmpty() && !here.isEmpty()) {
            EdgeLabel edge = named.getFirst();
            boolean turned = starts(edge, step.getDirection().opposite(), here);
            String advice = "không đi được bằng cạnh này";
            if (turned) {
                String opposite = word.startsWith("out") ? word.replace("out", "in") : word.replace("in", "out");
                advice = "phải dùng " + opposite + "('" + edge.name() + "')";
            }
            throw bad(
                    "Cạnh '%s' đi từ '%s' tới '%s', nên từ %s %s",
                    edge.name(), edge.sourceLabel(), edge.targetLabel(), named(here), advice);
        }
        if (step.returnsEdge()) {
            return possible;
        }
        return vertices(possible, step.getDirection().opposite());
    }

    private List<? extends Label> ends(Direction direction, List<? extends Label> here) {
        if (here == null) {
            return null;
        }
        if (here.stream().anyMatch(VertexLabel.class::isInstance)) {
            throw bad(
                    "%s chỉ dùng được ngay sau cạnh, nhưng chỗ này đang là %s",
                    switch (direction) {
                        case OUT -> "outV()";
                        case IN -> "inV()";
                        case BOTH -> "bothV() và otherV()";
                    },
                    named(here));
        }
        return vertices(here.stream().map(EdgeLabel.class::cast).toList(), direction);
    }

    /** Loại đỉnh ở một đầu cạnh: OUT là đầu đi, IN là đầu tới. */
    private List<VertexLabel> vertices(List<EdgeLabel> edges, Direction end) {
        return schema.vertexLabels().stream()
                .filter(vertex -> edges.stream().anyMatch(edge -> starts(edge, end, List.of(vertex))))
                .toList();
    }

    private static boolean starts(EdgeLabel edge, Direction direction, List<? extends Label> from) {
        return from.stream()
                .map(Label::name)
                .anyMatch(name -> direction != Direction.IN && name.equals(edge.sourceLabel())
                        || direction != Direction.OUT && name.equals(edge.targetLabel()));
    }

    private List<EdgeLabel> edges() {
        return schema.edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT)
                .toList();
    }

    private static boolean has(Label label, String key) {
        return label.properties().stream().map(Property::name).anyMatch(key::equals);
    }

    private static String named(List<? extends Label> labels) {
        return labels.size() > 3
                ? "nhiều loại " + kind(labels.getFirst())
                : labels.stream()
                        .map(label -> kind(label) + " '" + label.name() + "'")
                        .collect(Collectors.joining(", "));
    }

    private static String kind(Label label) {
        return label instanceof VertexLabel ? "đỉnh" : "cạnh";
    }
}

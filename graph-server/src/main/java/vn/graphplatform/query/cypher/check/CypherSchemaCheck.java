package vn.graphplatform.query.cypher.check;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Pattern;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;

/**
 * Tìm những chỗ đúng luật Cypher nhưng chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hoặc hỏi thuộc tính
 * mà loại đó không có. Người viết thì Cypher để yên. Câu do AI viết thì phải sửa hoặc báo, nếu không người hỏi sẽ tưởng
 * là không có dữ liệu.
 */
public final class CypherSchemaCheck {
    private static final int SAMPLE = 100;

    private final LimitedGraphSession data;
    private final Schema schema;
    private final Map<String, List<? extends Label>> known = new HashMap<>();
    private final NavigableMap<Integer, Repair> repairs = new TreeMap<>();

    private CypherSchemaCheck(LimitedGraphSession data) {
        this.data = data;
        this.schema = data.schema();
    }

    /**
     * Cách sửa một cạnh trong câu.
     *
     * @param turn xoay mũi tên lại
     * @param before cùng với {@code after} là đoạn đường còn thiếu ở bên trái và bên phải của cạnh
     */
    private record Repair(Pattern.Edge edge, boolean turn, String before, String after) {
        void apply(StringBuilder text) {
            text.insert(edge.end(), after);
            if (turn && edge.direction() == Direction.OUT) {
                text.deleteCharAt(edge.end() - 1).insert(edge.start(), '<');
            } else if (turn) {
                text.insert(edge.end(), '>').deleteCharAt(edge.start());
            }
            text.insert(edge.start(), before);
        }
    }

    /**
     * Sửa những cạnh mà schema cho biết chắc phải viết thế nào: xoay mũi tên viết ngược, và thêm đoạn đường bị bỏ qua.
     * Chỗ nào không chắc thì báo lỗi, kèm cách viết đúng.
     */
    public static String repair(LimitedGraphSession data, Clause.Statement statement, String query) {
        CypherSchemaCheck fit = new CypherSchemaCheck(data);
        // Một biến có thể được nói rõ loại ở một chỗ và dùng ở chỗ khác, nên đọc hết các loại trước.
        fit.walk(statement, new Visitor() {
            @Override
            public void pattern(Pattern pattern) {
                fit.learn(pattern);
            }
        });
        Set<String> renamed = new HashSet<>();
        statement.parts().forEach(part -> renamed(part, renamed));
        renamed.forEach(fit.known::remove);
        fit.walk(statement, new Visitor() {
            @Override
            public void pattern(Pattern pattern) {
                fit.check(pattern);
            }

            @Override
            public void property(String variable, String key) {
                fit.check(variable, key);
            }

            @Override
            public void searched(String variable, String key) {
                fit.checkText(variable, key);
            }
        });
        StringBuilder text = new StringBuilder(query);
        // Sửa từ cuối lên đầu để vị trí của những cạnh đứng trước không bị lệch.
        fit.repairs.descendingMap().values().forEach(repair -> repair.apply(text));
        return text.toString();
    }

    private interface Visitor {
        void pattern(Pattern pattern);

        default void property(String variable, String key) {}

        /** Thuộc tính được đưa cho hàm search(). */
        default void searched(String variable, String key) {}
    }

    private void walk(Clause.Statement statement, Visitor visitor) {
        for (List<Clause> part : statement.parts()) {
            for (Clause clause : part) {
                switch (clause) {
                    case Clause.Match match -> {
                        match.patterns().forEach(visitor::pattern);
                        walk(match.where(), visitor);
                    }
                    case Clause.Project project -> {
                        project.columns().forEach(column -> walk(column.value(), visitor));
                        project.order().forEach(order -> walk(order.value(), visitor));
                        walk(project.where(), visitor);
                    }
                    case Clause.Nested nested -> walk(nested.statement(), visitor);
                    default -> {}
                }
            }
        }
    }

    private void walk(Expr expr, Visitor visitor) {
        if (expr == null) {
            return;
        }
        if (expr instanceof Expr.PropertyOf(Expr.Variable(String name), String key)) {
            visitor.property(name, key);
        }
        if (expr instanceof Expr.Call call
                && call.function().equalsIgnoreCase("search")
                && !call.arguments().isEmpty()
                && call.arguments().getFirst() instanceof Expr.PropertyOf(Expr.Variable(String name), String key)) {
            visitor.searched(name, key);
        }
        if (expr instanceof Expr.Subquery subquery) {
            subquery.patterns().forEach(visitor::pattern);
            walk(subquery.where(), visitor);
            walk(subquery.result(), visitor);
            return;
        }
        expr.map(child -> {
            walk(child, visitor);
            return child;
        });
    }

    /** Những tên được WITH hoặc UNWIND gán cho thứ khác, nên không còn chắc là đỉnh hay cạnh nào. */
    private static void renamed(List<Clause> clauses, Set<String> names) {
        for (Clause clause : clauses) {
            switch (clause) {
                case Clause.Project project ->
                    project.columns().stream()
                            .filter(column -> !(column.value() instanceof Expr.Variable(String name)
                                    && name.equals(column.name())))
                            .forEach(column -> names.add(column.name()));
                case Clause.Unwind unwind -> names.add(unwind.variable());
                case Clause.Nested nested -> nested.statement().parts().forEach(part -> renamed(part, names));
                default -> {}
            }
        }
    }

    private void learn(Pattern pattern) {
        pattern.nodes().stream()
                .filter(node -> !node.labels().isEmpty())
                .forEach(node -> known.putIfAbsent(
                        node.variable(),
                        node.labels().stream().map(schema::vertexLabel).toList()));
        pattern.edges().stream()
                .filter(edge -> !edge.labels().isEmpty() && !edge.many())
                .forEach(edge -> known.putIfAbsent(edge.variable(), family(edge)));
    }

    private List<EdgeLabel> family(Pattern.Edge edge) {
        return edge.labels().stream()
                .map(schema::edgeLabel)
                .flatMap(label -> schema.family(label).stream())
                .distinct()
                .toList();
    }

    private void check(Pattern pattern) {
        for (int i = 0; i < pattern.edges().size(); i++) {
            Pattern.Edge edge = pattern.edges().get(i);
            if (edge.labels().isEmpty() || edge.many() || edge.direction() == Direction.BOTH) {
                continue;
            }
            Pattern.Node left = pattern.nodes().get(i);
            Pattern.Node right = pattern.nodes().get(i + 1);
            boolean forward = edge.direction() == Direction.OUT;
            Pattern.Node from = forward ? left : right;
            Pattern.Node to = forward ? right : left;
            List<EdgeLabel> labels = family(edge);
            if (labels.isEmpty() || links(labels, from, to)) {
                continue;
            }
            if (links(labels, to, from)) {
                repairs.put(edge.start(), new Repair(edge, true, "", ""));
                continue;
            }
            EdgeLabel label = labels.getFirst();
            String type = label.sourceLabel();
            boolean single =
                    labels.size() == 1 && type.equals(label.targetLabel()) && pattern.choice() == Pattern.Choice.EVERY;
            String before = single ? owner(left, label) : null;
            String after = single ? owner(right, label) : null;
            // Hỏi "An chuyển tiền cho ai" thì dễ viết thẳng người tới người, trong khi tiền đi từ tài khoản tới tài
            // khoản.
            if (before != null && after != null) {
                repairs.put(
                        edge.start(),
                        new Repair(
                                edge,
                                false,
                                before.isEmpty() ? "" : before + "(:`%s`)".formatted(type),
                                after.isEmpty() ? "" : "(:`%s`)".formatted(type) + reversed(after)));
                continue;
            }
            throw bad(
                    "Cạnh '%s' đi từ '%s' tới '%s', nên phải viết (:`%s`)-[:`%s`]->(:`%s`)",
                    label.name(),
                    label.sourceLabel(),
                    label.targetLabel(),
                    label.sourceLabel(),
                    label.name(),
                    label.targetLabel());
        }
    }

    /**
     * Bước đi từ đỉnh này tới loại mà cạnh thật sự nối, ví dụ từ người tới tài khoản của người đó. Không cần đi thêm
     * thì là chuỗi rỗng. Không chắc phải đi thế nào thì là null.
     */
    private String owner(Pattern.Node node, EdgeLabel wanted) {
        String thing = wanted.sourceLabel();
        if (could(node, thing)) {
            return "";
        }
        List<? extends Label> labels = known.get(node.variable());
        if (labels.size() != 1) {
            return null;
        }
        String owner = labels.getFirst().name();
        List<EdgeLabel> between = schema.edgeLabels().stream()
                .filter(label -> label.edgelabelType() != EdgeLabel.Type.PARENT
                        && (label.sourceLabel().equals(owner)
                                        && label.targetLabel().equals(thing)
                                || label.sourceLabel().equals(thing)
                                        && label.targetLabel().equals(owner)))
                .toList();
        if (between.size() != 1) {
            return null;
        }
        EdgeLabel label = between.getFirst();
        boolean out = label.sourceLabel().equals(owner);
        if (!belongs(thing, label, out ? Direction.IN : Direction.OUT)) {
            return null;
        }
        return (out ? "-[:`%s`]->" : "<-[:`%s`]-").formatted(label.name());
    }

    /**
     * Mỗi tài khoản chỉ có một chủ thì "chuyển cho An" chắc chắn là chuyển vào tài khoản của An. Còn một người làm ra
     * nhiều phần mềm thì "quen phần mềm" không có nghĩa là quen người làm ra nó.
     */
    private boolean belongs(String thing, EdgeLabel label, Direction toOwner) {
        List<Long> owners = data.vertices(Search.label(thing))
                .limit(SAMPLE)
                .map(vertex -> data.edges(vertex.id(), toOwner, List.of(label.name()))
                        .limit(2)
                        .count())
                .toList();
        return owners.contains(1L) && !owners.contains(2L);
    }

    private static String reversed(String step) {
        return step.startsWith("<") ? step.substring(1) + ">" : "<" + step.substring(0, step.length() - 1);
    }

    private boolean links(List<EdgeLabel> labels, Pattern.Node from, Pattern.Node to) {
        return labels.stream().anyMatch(label -> could(from, label.sourceLabel()) && could(to, label.targetLabel()));
    }

    /** Đỉnh này có thể thuộc loại đó không. Chưa biết loại thì là có thể. */
    private boolean could(Pattern.Node node, String label) {
        List<? extends Label> labels = known.get(node.variable());
        return labels == null || labels.stream().anyMatch(one -> one.name().equals(label));
    }

    private void checkText(String variable, String key) {
        List<Property> found = known.getOrDefault(variable, List.of()).stream()
                .flatMap(label -> label.property(key).stream())
                .toList();
        if (found.isEmpty() || found.stream().anyMatch(property -> property.dataType() == DataType.TEXT)) {
            return;
        }
        throw bad("'%s' không phải là chữ nên không dùng search() được. Hãy so sánh bằng =, <, >, <=, >=", key);
    }

    private void check(String variable, String key) {
        List<? extends Label> labels = known.get(variable);
        if (labels == null || labels.isEmpty() || SemanticChecker.isId(schema, key) || AlgorithmResults.isResult(key)) {
            return;
        }
        if (labels.stream().anyMatch(label -> label.property(key).isPresent())) {
            return;
        }
        String owners = Stream.<Label>concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
                .filter(label -> label.property(key).isPresent())
                .map(label -> (label instanceof EdgeLabel ? "cạnh '" : "đỉnh '") + label.name() + "'")
                .collect(Collectors.joining(", "));
        throw bad(
                "'%s' không có thuộc tính '%s'%s",
                labels.getFirst().name(), key, owners.isEmpty() ? "" : ". Thuộc tính này nằm ở " + owners);
    }
}
